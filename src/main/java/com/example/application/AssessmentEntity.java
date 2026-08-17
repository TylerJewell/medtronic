package com.example.application;

import akka.Done;
import akka.javasdk.annotations.Component;
import akka.javasdk.eventsourcedentity.EventSourcedEntity;
import com.example.domain.Assessment;
import com.example.domain.AssessmentEvent;
import com.example.domain.AssessmentOutcome;
import com.example.domain.Evidence;
import com.example.domain.EvidenceGrounding;
import com.example.domain.GroundingWindow;
import java.time.Instant;
import java.util.List;

/**
 * One framework judged on one dimension, keyed {@code frameworkId:dimensionId}.
 *
 * <p>This entity is where the system refuses to lie. A graded outcome is rejected unless every
 * quoted passage it rests on is present in a snapshot this system retrieved. The refusal happens
 * here, at the boundary, rather than in a prompt — a model that invents a capability also invents
 * a citation for it, so the only durable defence is one that does not consult the model.
 *
 * <p>Event sourced because the supersession history the spec requires is not an extra feature: it
 * is the journal.
 */
@Component(id = "assessment")
public class AssessmentEntity extends EventSourcedEntity<Assessment, AssessmentEvent> {

  @Override
  public Assessment emptyState() {
    return Assessment.empty();
  }

  /**
   * Records what an analyst concluded.
   *
   * <p>Rejections come back as an error carrying the reason, which the calling tool hands to the
   * model. Being told "that passage is not in the source" is an ordinary step in the loop: the
   * model then either finds a real passage or concludes the dimension is unknown.
   */
  public Effect<Done> record(RecordCommand command) {
    var outcome = command.outcome();

    var groundingFailure = groundingFailure(outcome, command.windows());
    if (groundingFailure != null) {
      return effects().error(groundingFailure);
    }

    if (outcome instanceof AssessmentOutcome.Graded graded
        && EvidenceGrounding.vendorOnly(graded.evidence())
        && command.independentSourceAvailable()) {
      return effects().error(
        "This grade rests only on the framework's own publisher while independent sources exist. "
        + "Quote an independent source, or report the dimension as unknown."
      );
    }

    var previous = currentState().outcome();
    var event = previous == null
      ? new AssessmentEvent.AssessmentRecorded(
          command.frameworkId(),
          command.dimensionId(),
          command.rubricVersion(),
          outcome,
          Instant.now()
        )
      : new AssessmentEvent.AssessmentSuperseded(
          command.frameworkId(),
          command.dimensionId(),
          previous,
          outcome,
          command.triggeringSnapshotId(),
          Instant.now()
        );

    return effects().persist(event).thenReply(s -> Done.getInstance());
  }

  /**
   * Records a researcher's correction. Kept alongside the system's conclusion rather than replacing
   * it, so a reader can see that a human disagreed and why.
   */
  public Effect<Done> override(OverrideCommand command) {
    if (!currentState().exists()) {
      return effects().error("Nothing to override — this dimension has not been assessed.");
    }
    if (command.author() == null || command.author().isBlank()) {
      return effects().error("An override must name its author.");
    }
    if (command.justification() == null || command.justification().isBlank()) {
      return effects().error("An override must justify itself.");
    }
    return effects()
      .persist(
        new AssessmentEvent.AssessmentOverridden(
          currentState().frameworkId(),
          currentState().dimensionId(),
          command.outcome(),
          command.author(),
          command.justification(),
          Instant.now()
        )
      )
      .thenReply(s -> Done.getInstance());
  }

  /**
   * Notes that sources went out of reach. The existing rating is retained rather than downgraded:
   * losing contact with a source is not evidence that what it said stopped being true.
   */
  public Effect<Done> markUnverifiable(String reason) {
    if (!currentState().exists()) {
      return effects().reply(Done.getInstance());
    }
    return effects()
      .persist(
        new AssessmentEvent.AssessmentMarkedUnverifiable(
          currentState().frameworkId(),
          currentState().dimensionId(),
          reason,
          Instant.now()
        )
      )
      .thenReply(s -> Done.getInstance());
  }

  public ReadOnlyEffect<Assessment> get() {
    return effects().reply(currentState());
  }

  /** Returns the reason a proposed outcome cannot be recorded, or null when it can. */
  private String groundingFailure(AssessmentOutcome outcome, List<GroundingWindow> windows) {
    if (outcome == null) {
      return "An assessment must reach some conclusion, including 'unknown'.";
    }
    List<Evidence> evidence = outcome.evidence();
    if (evidence.isEmpty()) {
      // The unknown variants legitimately carry no evidence; a graded one cannot exist without it,
      // because AssessmentOutcome.Graded refuses to be constructed empty.
      return null;
    }
    return EvidenceGrounding
      .rejectionReason(evidence, windows == null ? List.of() : windows)
      .orElse(null);
  }

  @Override
  public Assessment applyEvent(AssessmentEvent event) {
    return switch (event) {
      case AssessmentEvent.AssessmentRecorded e -> new Assessment(
        e.frameworkId(),
        e.dimensionId(),
        e.rubricVersion(),
        e.outcome(),
        e.assessedAt(),
        1,
        null
      );
      case AssessmentEvent.AssessmentSuperseded e -> new Assessment(
        e.frameworkId(),
        e.dimensionId(),
        currentState().rubricVersion(),
        e.after(),
        e.detectedAt(),
        currentState().revision() + 1,
        currentState().override()
      );
      case AssessmentEvent.AssessmentOverridden e -> new Assessment(
        currentState().frameworkId(),
        currentState().dimensionId(),
        currentState().rubricVersion(),
        currentState().outcome(),
        currentState().assessedAt(),
        currentState().revision(),
        new Assessment.ResearcherOverride(
          e.outcome(),
          e.author(),
          e.justification(),
          e.recordedAt()
        )
      );
      case AssessmentEvent.AssessmentMarkedUnverifiable e -> currentState();
    };
  }

  /**
   * @param windows one bounded slice of retrieved text per cited snapshot, against which the quotes
   *     are checked. Bounded rather than whole documents: a command carrying full pages would
   *     breach the replication ceiling on the busiest path in the system.
   * @param independentSourceAvailable whether a non-vendor source exists for this pair
   */
  public record RecordCommand(
    String frameworkId,
    String dimensionId,
    int rubricVersion,
    AssessmentOutcome outcome,
    List<GroundingWindow> windows,
    String triggeringSnapshotId,
    boolean independentSourceAvailable
  ) {}

  public record OverrideCommand(AssessmentOutcome outcome, String author, String justification) {}
}

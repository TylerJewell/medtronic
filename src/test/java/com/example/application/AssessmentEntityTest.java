package com.example.application;

import static org.assertj.core.api.Assertions.assertThat;

import akka.javasdk.testkit.EventSourcedTestKit;
import com.example.domain.AssessmentEvent;
import com.example.domain.AssessmentOutcome;
import com.example.domain.Evidence;
import com.example.domain.EvidenceGrounding;
import com.example.domain.Grade;
import com.example.domain.GroundingWindow;
import com.example.domain.SourceSnapshot;
import com.example.domain.SourceSnapshot.RetrievalOutcome;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The entity is the last place a fabricated claim can be stopped, so these tests are about what it
 * refuses rather than what it accepts.
 */
class AssessmentEntityTest {

  private static final String TEXT =
    "Agent and task state is persisted along the way, so work survives crashes and restarts.";

  private static SourceSnapshot snapshot() {
    return SourceSnapshot.retrieved(
      "snap-1", "https://doc.akka.io/x", Instant.now(), null, "h", TEXT
    );
  }

  /** The bounded slice a caller cuts from stored text; empty when the quote is not in the source. */
  private static List<GroundingWindow> windowsFor(AssessmentOutcome outcome) {
    return outcome
      .evidence()
      .stream()
      .map(e -> EvidenceGrounding.window("snap-1", snapshot().text(), e.quote()))
      .filter(java.util.Optional::isPresent)
      .map(java.util.Optional::get)
      .toList();
  }

  private static AssessmentEntity.RecordCommand command(AssessmentOutcome outcome) {
    return new AssessmentEntity.RecordCommand(
      "akka", "durable-execution", 1, outcome, windowsFor(outcome), null, false
    );
  }

  @Test
  void recordsAGradeWhoseQuoteIsPresentInTheSource() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var outcome = new AssessmentOutcome.Graded(
      Grade.FIRST_CLASS,
      List.of(Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", true))
    );

    var result = testKit.method(AssessmentEntity::record).invoke(command(outcome));

    assertThat(result.isError()).isFalse();
    assertThat(result.getNextEventOfType(AssessmentEvent.AssessmentRecorded.class)).isNotNull();
    assertThat(testKit.getState().outcome().isGraded()).isTrue();
  }

  @Test
  void refusesAGradeWhoseQuoteIsNotInTheWindowItWasGiven() {
    // The adversarial case for the entity: a window from the right snapshot is supplied, but the
    // quote is not in it. A caller that skipped its own check must still be refused here.
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var outcome = new AssessmentOutcome.Graded(
      Grade.FIRST_CLASS,
      List.of(Evidence.fromPublicSource("snap-1", "replicates across all regions automatically", true))
    );
    var realWindow = EvidenceGrounding
      .window("snap-1", snapshot().text(), "work survives crashes and restarts")
      .orElseThrow();
    var command = new AssessmentEntity.RecordCommand(
      "akka", "durable-execution", 1, outcome, List.of(realWindow), null, false
    );

    var result = testKit.method(AssessmentEntity::record).invoke(command);

    assertThat(result.isError()).isTrue();
    assertThat(result.getError()).contains("does not appear in snapshot");
    assertThat(testKit.getAllEvents()).isEmpty();
  }

  @Test
  void refusesAGradeWhenNoWindowWasSuppliedAtAll() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var outcome = new AssessmentOutcome.Graded(
      Grade.FIRST_CLASS,
      List.of(Evidence.fromPublicSource("snap-1", "an invented capability claim", true))
    );

    // windowsFor cannot cut a window for a quote that is not in the source, so none is supplied.
    var result = testKit.method(AssessmentEntity::record).invoke(command(outcome));

    assertThat(result.isError()).isTrue();
    assertThat(testKit.getAllEvents()).isEmpty();
  }

  @Test
  void refusesAWindowThatWouldBreachThePayloadCeiling() {
    // The bound is what keeps a command replicable; it is enforced where the window is built.
    org.junit.jupiter.api.Assertions.assertThrows(
      IllegalArgumentException.class,
      () -> new GroundingWindow("snap-1", "x".repeat(GroundingWindow.MAX_CHARS + 1))
    );
  }

  @Test
  void refusesAGradeCitingASnapshotThatWasNeverRetrieved() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var outcome = new AssessmentOutcome.Graded(
      Grade.SUPPORTED,
      List.of(Evidence.fromPublicSource("snap-imaginary", "anything", false))
    );

    var result = testKit.method(AssessmentEntity::record).invoke(command(outcome));

    assertThat(result.isError()).isTrue();
    assertThat(result.getError()).contains("never retrieved");
  }

  @Test
  void refusesAGradeRestingOnlyOnTheVendorWhenIndependentSourcesExist() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var outcome = new AssessmentOutcome.Graded(
      Grade.FIRST_CLASS,
      List.of(Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", true))
    );
    var command = new AssessmentEntity.RecordCommand(
      "akka", "durable-execution", 1, outcome, windowsFor(outcome), null, true
    );

    var result = testKit.method(AssessmentEntity::record).invoke(command);

    assertThat(result.isError()).isTrue();
    assertThat(result.getError()).contains("own publisher");
  }

  @Test
  void acceptsUnknownWithNoEvidenceAtAll() {
    // Unknown is a legitimate finding, not a failure to produce one.
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var result = testKit
      .method(AssessmentEntity::record)
      .invoke(command(new AssessmentOutcome.UnknownNoSource()));

    assertThat(result.isError()).isFalse();
    assertThat(testKit.getState().outcome()).isInstanceOf(AssessmentOutcome.UnknownNoSource.class);
  }

  @Test
  void keepsThePriorRatingWhenANewOneSupersedesIt() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    testKit
      .method(AssessmentEntity::record)
      .invoke(command(new AssessmentOutcome.UnknownNoSource()));

    var graded = new AssessmentOutcome.Graded(
      Grade.SUPPORTED,
      List.of(Evidence.fromPublicSource("snap-1", "work survives crashes", false))
    );
    var result = testKit.method(AssessmentEntity::record).invoke(command(graded));

    var superseded = result.getNextEventOfType(AssessmentEvent.AssessmentSuperseded.class);
    assertThat(superseded.before()).isInstanceOf(AssessmentOutcome.UnknownNoSource.class);
    assertThat(superseded.after().isGraded()).isTrue();
    assertThat(testKit.getState().revision()).isEqualTo(2);
  }

  @Test
  void refusesAnOverrideWithNoJustification() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    testKit.method(AssessmentEntity::record).invoke(command(new AssessmentOutcome.UnknownNoSource()));

    var result = testKit
      .method(AssessmentEntity::override)
      .invoke(
        new AssessmentEntity.OverrideCommand(
          new AssessmentOutcome.UnknownNoSource(), "vijay", "  "
        )
      );

    assertThat(result.isError()).isTrue();
  }

  @Test
  void keepsTheSystemsConclusionAlongsideAResearchersOverride() {
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    testKit.method(AssessmentEntity::record).invoke(command(new AssessmentOutcome.UnknownNoSource()));

    var corrected = new AssessmentOutcome.Graded(
      Grade.PARTIAL,
      List.of(Evidence.fromPublicSource("snap-1", "work survives crashes", false))
    );
    testKit
      .method(AssessmentEntity::override)
      .invoke(new AssessmentEntity.OverrideCommand(corrected, "vijay", "The 2.1 release notes cover this."));

    var state = testKit.getState();
    assertThat(state.effectiveOutcome().isGraded()).isTrue();
    assertThat(state.outcome()).isInstanceOf(AssessmentOutcome.UnknownNoSource.class);
    assertThat(state.override().author()).isEqualTo("vijay");
  }

  @Test
  void retainsTheRatingWhenSourcesBecomeUnreachable() {
    // Losing contact with a source is not evidence that what it said stopped being true.
    var testKit = EventSourcedTestKit.of(AssessmentEntity::new);
    var graded = new AssessmentOutcome.Graded(
      Grade.SUPPORTED,
      List.of(Evidence.fromPublicSource("snap-1", "work survives crashes", false))
    );
    testKit.method(AssessmentEntity::record).invoke(command(graded));

    testKit.method(AssessmentEntity::markUnverifiable).invoke("host stopped responding");

    assertThat(testKit.getState().outcome().isGraded()).isTrue();
  }
}

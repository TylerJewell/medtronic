package com.example.application;

import akka.Done;
import akka.javasdk.annotations.Component;
import akka.javasdk.eventsourcedentity.EventSourcedEntity;
import com.example.domain.Framework;
import com.example.domain.Framework.State;
import com.example.domain.FrameworkEvent;
import com.example.domain.SourceRef;
import java.time.Instant;
import java.util.Set;

/**
 * A framework's identity and lifecycle.
 *
 * <p>Event sourced because how a framework came to be tracked — who proposed it, on what evidence,
 * who accepted or declined it and why — is part of what a reader needs in order to trust the
 * comparison it appears in.
 */
@Component(id = "framework")
public class FrameworkEntity extends EventSourcedEntity<Framework, FrameworkEvent> {

  @Override
  public Framework emptyState() {
    return Framework.empty();
  }

  /** Records a framework discovered by the scout, awaiting a researcher's decision. */
  public Effect<Done> propose(ProposeCommand command) {
    if (currentState().exists()) {
      return effects().reply(Done.getInstance());
    }
    if (command.rationale() == null || command.rationale().isBlank()) {
      return effects().error("A proposal must say why the framework is in scope.");
    }
    return effects()
      .persist(
        new FrameworkEvent.FrameworkProposed(
          commandContext().entityId(),
          command.displayName(),
          command.publisher(),
          command.rationale(),
          command.supportingSnapshotId(),
          command.topic(),
          Instant.now(),
          command.relatedToThisSystem()
        )
      )
      .thenReply(s -> Done.getInstance());
  }

  /** Records a framework the researcher put on the watchlist directly, bypassing discovery. */
  public Effect<Done> seed(SeedCommand command) {
    if (currentState().exists()) {
      return effects().reply(Done.getInstance());
    }
    return effects()
      .persist(
        new FrameworkEvent.FrameworkSeeded(
          commandContext().entityId(),
          command.displayName(),
          command.publisher(),
          command.relatedToThisSystem()
        )
      )
      .thenReply(s -> Done.getInstance());
  }

  public Effect<Done> accept() {
    if (!currentState().exists()) {
      return effects().error("No such framework.");
    }
    if (currentState().state() == State.TRACKED) {
      return effects().reply(Done.getInstance());
    }
    if (currentState().sources().isEmpty()) {
      return effects().error(
        "A framework cannot be tracked without at least one source to read."
      );
    }
    return effects()
      .persist(new FrameworkEvent.FrameworkAccepted(commandContext().entityId(), Instant.now()))
      .thenReply(s -> Done.getInstance());
  }

  /**
   * Declines a proposal. The reason is mandatory and retained, which is what stops the same
   * candidate resurfacing on the next discovery run.
   */
  public Effect<Done> reject(String reason) {
    if (!currentState().exists()) {
      return effects().error("No such framework.");
    }
    if (reason == null || reason.isBlank()) {
      return effects().error("A rejection must state its reason.");
    }
    return effects()
      .persist(
        new FrameworkEvent.FrameworkRejected(commandContext().entityId(), reason, Instant.now())
      )
      .thenReply(s -> Done.getInstance());
  }

  /** Marks a project abandoned or absorbed. Never a deletion — that a project died is a finding. */
  public Effect<Done> archive(String reason) {
    if (!currentState().exists()) {
      return effects().error("No such framework.");
    }
    if (reason == null || reason.isBlank()) {
      return effects().error("Archiving must state its reason.");
    }
    return effects()
      .persist(
        new FrameworkEvent.FrameworkArchived(commandContext().entityId(), reason, Instant.now())
      )
      .thenReply(s -> Done.getInstance());
  }

  public Effect<Done> addSource(SourceRef source) {
    if (!currentState().exists()) {
      return effects().error("No such framework.");
    }
    return effects()
      .persist(new FrameworkEvent.SourceAdded(commandContext().entityId(), source))
      .thenReply(s -> Done.getInstance());
  }

  public Effect<Done> recordAliases(Set<String> aliases) {
    if (!currentState().exists()) {
      return effects().error("No such framework.");
    }
    return effects()
      .persist(new FrameworkEvent.AliasRecorded(commandContext().entityId(), aliases))
      .thenReply(s -> Done.getInstance());
  }

  public ReadOnlyEffect<Framework> get() {
    return effects().reply(currentState());
  }

  @Override
  public Framework applyEvent(FrameworkEvent event) {
    return switch (event) {
      case FrameworkEvent.FrameworkProposed e -> new Framework(
        e.frameworkId(),
        e.displayName(),
        Set.of(),
        e.publisher(),
        State.PROPOSED,
        null,
        java.util.List.of(),
        new Framework.Proposal(e.rationale(), e.supportingSnapshotId(), e.proposedAt(), e.topic()),
        e.relatedToThisSystem()
      );
      case FrameworkEvent.FrameworkSeeded e -> new Framework(
        e.frameworkId(),
        e.displayName(),
        Set.of(),
        e.publisher(),
        State.PROPOSED,
        null,
        java.util.List.of(),
        new Framework.Proposal("Seeded by a researcher", null, Instant.now(), "seed"),
        e.relatedToThisSystem()
      );
      case FrameworkEvent.FrameworkAccepted e -> currentState().transitionTo(State.TRACKED, null);
      case FrameworkEvent.FrameworkRejected e -> currentState()
        .transitionTo(State.REJECTED, e.reason());
      case FrameworkEvent.FrameworkArchived e -> currentState()
        .transitionTo(State.ARCHIVED, e.reason());
      case FrameworkEvent.SourceAdded e -> currentState().withSource(e.source());
      case FrameworkEvent.AliasRecorded e -> new Framework(
        currentState().frameworkId(),
        currentState().displayName(),
        e.aliases(),
        currentState().publisher(),
        currentState().state(),
        currentState().stateReason(),
        currentState().sources(),
        currentState().proposal(),
        currentState().relatedToThisSystem()
      );
    };
  }

  public record ProposeCommand(
    String displayName,
    String publisher,
    String rationale,
    String supportingSnapshotId,
    String topic,
    boolean relatedToThisSystem
  ) {}

  public record SeedCommand(String displayName, String publisher, boolean relatedToThisSystem) {}
}

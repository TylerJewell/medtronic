package com.example.application;

import akka.javasdk.annotations.Component;
import akka.javasdk.annotations.Consume;
import akka.javasdk.annotations.Query;
import akka.javasdk.annotations.Table;
import akka.javasdk.view.TableUpdater;
import akka.javasdk.view.View;
import com.example.domain.Framework;
import com.example.domain.FrameworkEvent;
import java.util.List;

/** Frameworks by lifecycle state: the watchlist, and the proposals waiting on a decision. */
@Component(id = "framework-directory")
public class FrameworkDirectoryView extends View {

  @Table("framework_directory")
  @Consume.FromEventSourcedEntity(FrameworkEntity.class)
  public static class Updater extends TableUpdater<FrameworkRow> {

    public Effect<FrameworkRow> onEvent(FrameworkEvent event) {
      return switch (event) {
        case FrameworkEvent.FrameworkProposed e -> effects()
          .updateRow(
            new FrameworkRow(
              e.frameworkId(),
              e.displayName(),
              e.publisher(),
              Framework.State.PROPOSED.name(),
              null,
              e.rationale(),
              e.topic(),
              e.proposedAt().toString(),
              e.relatedToThisSystem(),
              0
            )
          );
        case FrameworkEvent.FrameworkSeeded e -> effects()
          .updateRow(
            new FrameworkRow(
              e.frameworkId(),
              e.displayName(),
              e.publisher(),
              Framework.State.PROPOSED.name(),
              null,
              "Seeded by a researcher",
              "seed",
              null,
              e.relatedToThisSystem(),
              0
            )
          );
        case FrameworkEvent.FrameworkAccepted e -> effects()
          .updateRow(rowState().withState(Framework.State.TRACKED.name(), null));
        case FrameworkEvent.FrameworkRejected e -> effects()
          .updateRow(rowState().withState(Framework.State.REJECTED.name(), e.reason()));
        case FrameworkEvent.FrameworkArchived e -> effects()
          .updateRow(rowState().withState(Framework.State.ARCHIVED.name(), e.reason()));
        case FrameworkEvent.SourceAdded e -> effects().updateRow(rowState().withOneMoreSource());
        case FrameworkEvent.AliasRecorded e -> effects().ignore();
      };
    }
  }

  @Query("SELECT * AS frameworks FROM framework_directory WHERE state = :state")
  public QueryEffect<FrameworkRows> byState(String state) {
    return queryResult();
  }

  @Query("SELECT * AS frameworks FROM framework_directory")
  public QueryEffect<FrameworkRows> all() {
    return queryResult();
  }

  /**
   * A row in the directory table. Absent text is stored as an empty string rather than null: the
   * view store rejects a missing field outright, and a rejected row silently stalls the whole
   * projection rather than failing the write that caused it.
   */
  public record FrameworkRow(
    String frameworkId,
    String displayName,
    String publisher,
    String state,
    String stateReason,
    String rationale,
    String topic,
    String proposedAt,
    boolean relatedToThisSystem,
    int sourceCount
  ) {
    public FrameworkRow {
      frameworkId = orEmpty(frameworkId);
      displayName = orEmpty(displayName);
      publisher = orEmpty(publisher);
      state = orEmpty(state);
      stateReason = orEmpty(stateReason);
      rationale = orEmpty(rationale);
      topic = orEmpty(topic);
      proposedAt = orEmpty(proposedAt);
    }

    private static String orEmpty(String value) {
      return value == null ? "" : value;
    }

    FrameworkRow withState(String next, String reason) {
      return new FrameworkRow(
        frameworkId, displayName, publisher, next, reason, rationale, topic, proposedAt,
        relatedToThisSystem, sourceCount
      );
    }

    FrameworkRow withOneMoreSource() {
      return new FrameworkRow(
        frameworkId, displayName, publisher, state, stateReason, rationale, topic, proposedAt,
        relatedToThisSystem, sourceCount + 1
      );
    }
  }

  public record FrameworkRows(List<FrameworkRow> frameworks) {}
}

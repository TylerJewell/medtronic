package com.example.domain;

import akka.javasdk.annotations.TypeName;
import java.time.Instant;
import java.util.Set;

/** Lifecycle facts about a framework. The journal is the audit trail of what was tracked and why. */
public sealed interface FrameworkEvent {
  @TypeName("framework-proposed")
  record FrameworkProposed(
    String frameworkId,
    String displayName,
    String publisher,
    String rationale,
    String supportingSnapshotId,
    String topic,
    Instant proposedAt,
    boolean relatedToThisSystem
  ) implements FrameworkEvent {}

  @TypeName("framework-seeded")
  record FrameworkSeeded(
    String frameworkId,
    String displayName,
    String publisher,
    boolean relatedToThisSystem
  ) implements FrameworkEvent {}

  @TypeName("framework-accepted")
  record FrameworkAccepted(String frameworkId, Instant acceptedAt) implements FrameworkEvent {}

  @TypeName("framework-rejected")
  record FrameworkRejected(String frameworkId, String reason, Instant rejectedAt)
    implements FrameworkEvent {}

  @TypeName("framework-archived")
  record FrameworkArchived(String frameworkId, String reason, Instant archivedAt)
    implements FrameworkEvent {}

  @TypeName("framework-source-added")
  record SourceAdded(String frameworkId, SourceRef source) implements FrameworkEvent {}

  @TypeName("framework-alias-recorded")
  record AliasRecorded(String frameworkId, Set<String> aliases) implements FrameworkEvent {}
}

package com.example.domain;

import akka.javasdk.annotations.TypeName;
import java.time.Instant;

/**
 * Facts about how a rating came to be what it is.
 *
 * <p>The journal is the supersession history the spec asks for — history is not a feature layered
 * on top of the assessment, it is how the assessment is stored.
 */
public sealed interface AssessmentEvent {
  @TypeName("assessment-recorded")
  record AssessmentRecorded(
    String frameworkId,
    String dimensionId,
    int rubricVersion,
    AssessmentOutcome outcome,
    Instant assessedAt
  ) implements AssessmentEvent {}

  /** A rating replaced because its source material changed under it. */
  @TypeName("assessment-superseded")
  record AssessmentSuperseded(
    String frameworkId,
    String dimensionId,
    AssessmentOutcome before,
    AssessmentOutcome after,
    String triggeringSnapshotId,
    Instant detectedAt
  ) implements AssessmentEvent {}

  @TypeName("assessment-overridden")
  record AssessmentOverridden(
    String frameworkId,
    String dimensionId,
    AssessmentOutcome outcome,
    String author,
    String justification,
    Instant recordedAt
  ) implements AssessmentEvent {}

  /**
   * Sources went unreachable. The existing rating is kept rather than downgraded — losing contact
   * with a source is not evidence that its claim became false.
   */
  @TypeName("assessment-unverifiable")
  record AssessmentMarkedUnverifiable(
    String frameworkId,
    String dimensionId,
    String reason,
    Instant detectedAt
  ) implements AssessmentEvent {}
}

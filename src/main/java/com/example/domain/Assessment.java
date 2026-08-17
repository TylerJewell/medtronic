package com.example.domain;

import java.time.Instant;

/**
 * One framework judged on one dimension.
 *
 * <p>{@code assessedAt} drives staleness and is never accompanied by a stored "stale" flag — a
 * stored flag is wrong the moment the clock moves past it.
 *
 * @param override a researcher's correction, kept alongside rather than replacing the system's own
 *     conclusion so the disagreement stays visible
 */
public record Assessment(
  String frameworkId,
  String dimensionId,
  int rubricVersion,
  AssessmentOutcome outcome,
  Instant assessedAt,
  long revision,
  ResearcherOverride override
) {

  public static Assessment empty() {
    return new Assessment(null, null, 0, null, null, 0, null);
  }

  public boolean exists() {
    return outcome != null;
  }

  /** The outcome a reader should act on: the researcher's, when one has been recorded. */
  public AssessmentOutcome effectiveOutcome() {
    return override != null ? override.outcome() : outcome;
  }

  public boolean overridden() {
    return override != null;
  }

  /** A correction by a named person, with their reasoning. Anonymous overrides are not permitted. */
  public record ResearcherOverride(
    AssessmentOutcome outcome,
    String author,
    String justification,
    Instant recordedAt
  ) {
    public ResearcherOverride {
      if (author == null || author.isBlank()) {
        throw new IllegalArgumentException("an override must name its author");
      }
      if (justification == null || justification.isBlank()) {
        throw new IllegalArgumentException("an override must justify itself");
      }
    }
  }
}

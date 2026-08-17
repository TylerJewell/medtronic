package com.example.domain;

/**
 * Ordinal support level for one framework on one dimension.
 *
 * <p>Ordinal rather than numeric: the evidence supports ranking, not precision. There is no
 * {@code UNKNOWN} member here — the absence of a grade is a different shape of answer and is
 * modelled as a separate {@link AssessmentOutcome} variant so it cannot be sorted, averaged, or
 * compared against a real grade.
 */
public enum Grade {
  ABSENT,
  PARTIAL,
  SUPPORTED,
  FIRST_CLASS;

  /** Ranking position, lowest first. Only meaningful between two graded outcomes. */
  public int rank() {
    return ordinal();
  }
}

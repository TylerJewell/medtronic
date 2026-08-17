package com.example.domain;

import java.time.Instant;

/**
 * What was actually retrieved from a source at a point in time.
 *
 * <p>Written before any model reads it and never updated in place — a re-fetch produces a new
 * snapshot. Both properties are load-bearing: the first is what allows a quote to be checked
 * against its source, and the second is what allows a comparison produced months ago to be
 * regenerated with the same values.
 *
 * @param snapshotId derived from url and retrieval time
 * @param text extracted text exactly as retrieved; empty unless the outcome is RETRIEVED
 * @param contentHash used to detect that a source has changed
 * @param publishedAt when the source declares itself published, or null when it does not say
 */
public record SourceSnapshot(
  String snapshotId,
  String url,
  Instant retrievedAt,
  Instant publishedAt,
  String contentHash,
  String text,
  RetrievalOutcome outcome
) {

  public SourceSnapshot {
    if (snapshotId == null || snapshotId.isBlank()) {
      throw new IllegalArgumentException("a snapshot needs an id");
    }
    if (url == null || url.isBlank()) throw new IllegalArgumentException("a snapshot needs a url");
    if (retrievedAt == null) throw new IllegalArgumentException("a snapshot needs a retrieval time");
    if (outcome == null) throw new IllegalArgumentException("a snapshot needs an outcome");
    if (outcome == RetrievalOutcome.RETRIEVED && (text == null || text.isBlank())) {
      throw new IllegalArgumentException("a retrieved snapshot must carry its text");
    }
    if (text == null) text = "";
  }

  public boolean readable() {
    return outcome == RetrievalOutcome.RETRIEVED;
  }

  public enum RetrievalOutcome {
    RETRIEVED,
    UNREACHABLE,
    EXCLUDED_BY_POLICY
  }
}

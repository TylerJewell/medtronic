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
 * @param text extracted text as retrieved, capped at {@link #MAX_TEXT_CHARS}; empty unless the
 *     outcome is RETRIEVED
 * @param contentHash used to detect that a source has changed
 * @param publishedAt when the source declares itself published, or null when it does not say
 * @param truncated whether the page ran past the cap, so a quote that cannot be grounded can be
 *     explained rather than looking like an invention
 */
public record SourceSnapshot(
  String snapshotId,
  String url,
  Instant retrievedAt,
  Instant publishedAt,
  String contentHash,
  String text,
  RetrievalOutcome outcome,
  boolean truncated
) {

  /**
   * Upper bound on stored page text. State above roughly a megabyte stops replicating across
   * regions, and a snapshot that cannot replicate is a snapshot that cannot back a rating
   * everywhere the comparison is read.
   */
  public static final int MAX_TEXT_CHARS = 400_000;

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
    if (text.length() > MAX_TEXT_CHARS) {
      throw new IllegalArgumentException(
        "snapshot text exceeds " + MAX_TEXT_CHARS + " characters; cap it at retrieval"
      );
    }
  }

  /** Stores what fits and records that the rest was dropped. */
  public static SourceSnapshot retrieved(
    String snapshotId,
    String url,
    Instant retrievedAt,
    Instant publishedAt,
    String contentHash,
    String text
  ) {
    var overlong = text != null && text.length() > MAX_TEXT_CHARS;
    var kept = overlong ? text.substring(0, MAX_TEXT_CHARS) : text;
    return new SourceSnapshot(
      snapshotId, url, retrievedAt, publishedAt, contentHash, kept,
      RetrievalOutcome.RETRIEVED, overlong
    );
  }

  /** A source that could not be read, or that policy said not to read. */
  public static SourceSnapshot unread(
    String snapshotId,
    String url,
    Instant retrievedAt,
    RetrievalOutcome outcome
  ) {
    return new SourceSnapshot(snapshotId, url, retrievedAt, null, "", "", outcome, false);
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

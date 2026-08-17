package com.example.domain;

/**
 * A passage quoted from one {@link SourceSnapshot}, and the unit that justifies every rating.
 *
 * <p>Immutable and always tied to a snapshot: a quote with no snapshot behind it cannot be checked,
 * and an unverifiable quote is indistinguishable from an invented one.
 *
 * @param snapshotId the snapshot the quote was taken from
 * @param quote the passage, verbatim
 * @param vendorSourced true when the snapshot's publisher is the framework's own publisher
 * @param classification confidentiality of the underlying source
 */
public record Evidence(
  String snapshotId,
  String quote,
  boolean vendorSourced,
  Classification classification
) {

  public Evidence {
    if (snapshotId == null || snapshotId.isBlank()) {
      throw new IllegalArgumentException("evidence must reference a snapshot");
    }
    if (quote == null || quote.isBlank()) {
      throw new IllegalArgumentException("evidence must carry a quote");
    }
    if (classification == null) {
      throw new IllegalArgumentException("evidence must carry a classification");
    }
  }

  public static Evidence fromPublicSource(String snapshotId, String quote, boolean vendorSourced) {
    return new Evidence(snapshotId, quote, vendorSourced, Classification.PUBLIC);
  }

  public enum Classification {
    /** The only value permitted in this release; see spec FR-030. */
    PUBLIC,
    INTERNAL,
    CONFIDENTIAL
  }
}

package com.example.domain;

import java.text.Normalizer;
import java.util.List;

/**
 * Decides whether a quoted passage really came from the source it claims.
 *
 * <p>This is the check the rest of the system's credibility rests on. A model asked to cite its
 * sources will do so whether or not the passage exists, and a fabricated capability claim arrives
 * with a fabricated citation attached — so an instruction to cite is not a control. A quote is
 * accepted only when it appears in text this system retrieved and stored itself, which is a
 * property no amount of fluent output can satisfy.
 *
 * <p>Pure functions over values: no model, no I/O, no framework types.
 */
public final class EvidenceGrounding {

  private EvidenceGrounding() {}

  /**
   * True when {@code evidence} quotes text that is actually present in {@code snapshot}.
   *
   * <p>Comparison is whitespace- and Unicode-normalized, because HTML extraction rewraps lines and
   * substitutes typographic characters. It is deliberately not case-folded and not
   * punctuation-stripped: a passage that matches only after that much rewriting is no longer the
   * same claim, and accepting it would reopen the hole this check exists to close.
   */
  public static boolean isGrounded(Evidence evidence, SourceSnapshot snapshot) {
    if (evidence == null || snapshot == null) return false;
    if (!snapshot.readable()) return false;
    if (!snapshot.snapshotId().equals(evidence.snapshotId())) return false;

    var haystack = normalize(snapshot.text());
    var needle = normalize(evidence.quote());
    return !needle.isEmpty() && haystack.contains(needle);
  }

  /**
   * Explains why a proposed assessment cannot be recorded, or returns empty when it can.
   *
   * <p>Returns a reason rather than a boolean because the reason is fed back to the model, which
   * then either finds a real passage or concludes the dimension is unknown. A rejection is an
   * ordinary step in the loop, not an error condition.
   */
  public static java.util.Optional<String> rejectionReason(
    List<Evidence> evidence,
    List<SourceSnapshot> snapshots
  ) {
    if (evidence == null || evidence.isEmpty()) {
      return java.util.Optional.of(
        "No evidence supplied. A grade requires at least one quoted passage from a retrieved source."
      );
    }
    for (var item : evidence) {
      var snapshot = snapshots
        .stream()
        .filter(s -> s.snapshotId().equals(item.snapshotId()))
        .findFirst();
      if (snapshot.isEmpty()) {
        return java.util.Optional.of(
          "Evidence refers to snapshot '" +
          item.snapshotId() +
          "', which was never retrieved. Quote only from sources you fetched in this task."
        );
      }
      if (!snapshot.get().readable()) {
        return java.util.Optional.of(
          "Snapshot '" + item.snapshotId() + "' could not be read, so nothing can be quoted from it."
        );
      }
      if (!isGrounded(item, snapshot.get())) {
        return java.util.Optional.of(
          "The quoted passage does not appear in snapshot '" +
          item.snapshotId() +
          "'. Quote the source verbatim rather than paraphrasing or summarizing it."
        );
      }
    }
    return java.util.Optional.empty();
  }

  /**
   * True when every supporting passage came from the framework's own publisher.
   *
   * <p>Vendor material is evidence, but a rating resting only on it when independent material
   * exists is a marketing claim wearing a citation.
   */
  public static boolean vendorOnly(List<Evidence> evidence) {
    return evidence != null && !evidence.isEmpty() && evidence.stream().allMatch(Evidence::vendorSourced);
  }

  private static String normalize(String raw) {
    if (raw == null) return "";
    var unicode = Normalizer.normalize(raw, Normalizer.Form.NFKC);
    return unicode.replaceAll("\\s+", " ").trim();
  }
}

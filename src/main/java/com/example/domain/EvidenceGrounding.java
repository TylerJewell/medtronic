package com.example.domain;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;

/**
 * Decides whether a quoted passage really came from the source it claims.
 *
 * <p>This is the check the rest of the system's credibility rests on. A model asked to cite its
 * sources will do so whether or not the passage exists, and a fabricated capability claim arrives
 * with a fabricated citation attached — so an instruction to cite is not a control. A quote is
 * accepted only when it appears in text this system retrieved and stored itself, which is a
 * property no amount of fluent output can satisfy.
 *
 * <p>Verification runs against a {@link GroundingWindow} rather than a whole document. The window
 * is cut from retrieved text by {@link #window}, which fails when the quote is not there, so the
 * extraction is itself the first check and the entity-side comparison is the second. Neither step
 * consults the model, and the payload stays bounded.
 *
 * <p>Pure functions over values: no model, no I/O, no framework types.
 */
public final class EvidenceGrounding {

  /** Context kept on each side of a quote, so a reader can see the passage in its surroundings. */
  private static final int CONTEXT_CHARS = 300;

  private EvidenceGrounding() {}

  /**
   * Cuts the window containing {@code quote} out of retrieved text, or returns empty when the quote
   * is not present. Empty is the signal that the passage was never in the source.
   */
  public static Optional<GroundingWindow> window(
    String snapshotId,
    String snapshotText,
    String quote
  ) {
    var haystack = normalize(snapshotText);
    var needle = normalize(quote);
    if (needle.isEmpty()) return Optional.empty();

    var at = haystack.indexOf(needle);
    if (at < 0) return Optional.empty();

    // A quote longer than the window cannot be carried whole. Keep its head: the comparison then
    // fails honestly rather than passing on a fragment that was never checked.
    if (needle.length() > GroundingWindow.MAX_CHARS) return Optional.empty();

    var slack = GroundingWindow.MAX_CHARS - needle.length();
    var context = Math.min(CONTEXT_CHARS, slack / 2);
    var from = Math.max(0, at - context);
    var to = Math.min(haystack.length(), at + needle.length() + context);
    return Optional.of(new GroundingWindow(snapshotId, haystack.substring(from, to)));
  }

  /**
   * True when {@code evidence} quotes text present in the window cut from its own snapshot.
   *
   * <p>Comparison is whitespace- and Unicode-normalized, because HTML extraction rewraps lines and
   * substitutes typographic characters. It is deliberately not case-folded and not
   * punctuation-stripped: a passage that matches only after that much rewriting is no longer the
   * same claim, and accepting it would reopen the hole this check exists to close.
   */
  public static boolean isGrounded(Evidence evidence, GroundingWindow window) {
    if (evidence == null || window == null) return false;
    if (!window.snapshotId().equals(evidence.snapshotId())) return false;

    var needle = normalize(evidence.quote());
    return !needle.isEmpty() && window.text().contains(needle);
  }

  /**
   * Explains why a proposed assessment cannot be recorded, or returns empty when it can.
   *
   * <p>Returns a reason rather than a boolean because the reason is fed back to the model, which
   * then either finds a real passage or concludes the dimension is unknown. A rejection is an
   * ordinary step in the loop, not an error condition.
   */
  public static Optional<String> rejectionReason(
    List<Evidence> evidence,
    List<GroundingWindow> windows
  ) {
    if (evidence == null || evidence.isEmpty()) {
      return Optional.of(
        "No evidence supplied. A grade requires at least one quoted passage from a retrieved source."
      );
    }
    for (var item : evidence) {
      var window = windows == null
        ? Optional.<GroundingWindow>empty()
        : windows.stream().filter(w -> w.snapshotId().equals(item.snapshotId())).findFirst();
      if (window.isEmpty()) {
        return Optional.of(
          "Evidence refers to snapshot '" +
          item.snapshotId() +
          "', which was never retrieved. Quote only from sources you fetched in this task."
        );
      }
      if (!isGrounded(item, window.get())) {
        return Optional.of(
          "The quoted passage does not appear in snapshot '" +
          item.snapshotId() +
          "'. Quote the source verbatim rather than paraphrasing or summarizing it."
        );
      }
    }
    return Optional.empty();
  }

  /**
   * True when every supporting passage came from the framework's own publisher.
   *
   * <p>Vendor material is evidence, but a rating resting only on it when independent material
   * exists is a marketing claim wearing a citation.
   */
  public static boolean vendorOnly(List<Evidence> evidence) {
    return evidence != null
      && !evidence.isEmpty()
      && evidence.stream().allMatch(Evidence::vendorSourced);
  }

  static String normalize(String raw) {
    if (raw == null) return "";
    var unicode = Normalizer.normalize(raw, Normalizer.Form.NFKC);
    return unicode.replaceAll("\\s+", " ").trim();
  }
}

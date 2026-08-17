package com.example.domain;

/**
 * The slice of a stored source that contains a quoted passage, plus a little context.
 *
 * <p>Exists so that verifying a quote does not require carrying a whole document. Snapshot text is
 * unbounded — a documentation page can run to megabytes — and passing it through a command payload
 * would breach the replication ceiling on exactly the path the system uses most.
 *
 * <p>The text is normalized, because that is the form the check compares against. A window is built
 * only by locating the quote inside retrieved text, so a window that could not be built is itself
 * the signal that the quote was never in the source.
 *
 * @param text normalized source text surrounding the quote, never longer than {@link #MAX_CHARS}
 */
public record GroundingWindow(String snapshotId, String text) {

  /** Upper bound on one window. Keeps a full command payload well inside the 1 MB ceiling. */
  public static final int MAX_CHARS = 2_000;

  public GroundingWindow {
    if (snapshotId == null || snapshotId.isBlank()) {
      throw new IllegalArgumentException("a window must name its snapshot");
    }
    if (text == null) throw new IllegalArgumentException("a window must carry text");
    if (text.length() > MAX_CHARS) {
      throw new IllegalArgumentException(
        "a grounding window may not exceed " + MAX_CHARS + " characters; got " + text.length()
      );
    }
  }
}

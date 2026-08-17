package com.example.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * How long ago a rating was last verified against its sources.
 *
 * <p>Always computed, never stored. A persisted staleness flag is correct only at the instant it is
 * written, and a comparison that looks current because nobody re-ran a job is the decay this
 * feature exists to prevent.
 */
public final class Staleness {

  public static final Duration DEFAULT_WINDOW = Duration.ofDays(30);

  private Staleness() {}

  public static boolean isStale(Instant assessedAt, Instant now, Duration window) {
    if (assessedAt == null) return false;
    return assessedAt.plus(window).isBefore(now);
  }

  public static boolean isStale(Instant assessedAt, Instant now) {
    return isStale(assessedAt, now, DEFAULT_WINDOW);
  }

  public static long daysSince(Instant assessedAt, Instant now) {
    if (assessedAt == null) return 0;
    return Duration.between(assessedAt, now).toDays();
  }
}

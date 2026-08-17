package com.example.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class StalenessTest {

  private static final Instant NOW = Instant.parse("2026-08-17T12:00:00Z");

  @Test
  void anAssessmentInsideTheWindowIsCurrent() {
    var assessed = NOW.minus(Duration.ofDays(29));
    assertThat(Staleness.isStale(assessed, NOW)).isFalse();
  }

  @Test
  void anAssessmentPastTheWindowIsStale() {
    var assessed = NOW.minus(Duration.ofDays(31));
    assertThat(Staleness.isStale(assessed, NOW)).isTrue();
  }

  @Test
  void theBoundaryItselfIsNotYetStale() {
    var assessed = NOW.minus(Staleness.DEFAULT_WINDOW);
    assertThat(Staleness.isStale(assessed, NOW)).isFalse();
  }

  @Test
  void aNeverAssessedDimensionIsNotStale() {
    // Nothing has decayed, because nothing was ever established. It reads as Unknown instead.
    assertThat(Staleness.isStale(null, NOW)).isFalse();
  }

  @Test
  void reportsHowLongAgoTheAssessmentWasMade() {
    assertThat(Staleness.daysSince(NOW.minus(Duration.ofDays(45)), NOW)).isEqualTo(45);
  }

  @Test
  void honoursAConfiguredWindow() {
    var assessed = NOW.minus(Duration.ofDays(10));
    assertThat(Staleness.isStale(assessed, NOW, Duration.ofDays(7))).isTrue();
    assertThat(Staleness.isStale(assessed, NOW, Duration.ofDays(14))).isFalse();
  }
}

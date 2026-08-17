package com.example.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.domain.SourceSnapshot.RetrievalOutcome;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * The load-bearing tests. If a fabricated quote can be recorded as evidence, every guarantee the
 * console makes to a reader is void, so the adversarial cases matter more than the happy path.
 */
class EvidenceGroundingTest {

  private static final String DOC =
    """
    An Autonomous Agent is a model-driven component that runs as a durable process.
    Agent and task state is persisted along the way, so work survives crashes and restarts.
    """;

  private SourceSnapshot snapshot() {
    return SourceSnapshot.retrieved(
      "snap-1",
      "https://doc.akka.io/sdk/autonomous-agents.html",
      Instant.parse("2026-08-01T00:00:00Z"),
      null,
      "hash-1",
      DOC
    );
  }

  /** The window a real caller would build: cut from stored text, or absent when the quote is not there. */
  private java.util.Optional<GroundingWindow> windowFor(String quote) {
    var snap = snapshot();
    return EvidenceGrounding.window(snap.snapshotId(), snap.text(), quote);
  }

  private boolean grounded(Evidence evidence) {
    var window = windowFor(evidence.quote());
    return window.isPresent() && EvidenceGrounding.isGrounded(evidence, window.get());
  }

  @Test
  void acceptsAPassageThatAppearsInTheSource() {
    var evidence = Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", true);
    assertThat(grounded(evidence)).isTrue();
  }

  @Test
  void acceptsAPassageWhoseWhitespaceWasRewrappedByExtraction() {
    var evidence = Evidence.fromPublicSource(
      "snap-1",
      "durable process.\n   Agent and task state is persisted",
      true
    );
    assertThat(grounded(evidence)).isTrue();
  }

  @Test
  void rejectsAPlausibleQuoteThatWasNeverInTheSource() {
    // The failure mode this check exists for: fluent, on-topic, and entirely invented.
    var evidence = Evidence.fromPublicSource(
      "snap-1",
      "Autonomous Agents replicate their state across all regions automatically",
      true
    );
    assertThat(grounded(evidence)).isFalse();
  }

  @Test
  void rejectsAParaphraseOfSomethingTheSourceDoesSay() {
    var evidence = Evidence.fromPublicSource("snap-1", "state is saved so work survives restarts", true);
    assertThat(grounded(evidence)).isFalse();
  }

  @Test
  void rejectsAQuoteAttributedToADifferentSnapshot() {
    var evidence = Evidence.fromPublicSource("snap-other", "work survives crashes and restarts", true);
    var windowFromRealSnapshot = windowFor("work survives crashes and restarts").orElseThrow();
    assertThat(EvidenceGrounding.isGrounded(evidence, windowFromRealSnapshot)).isFalse();
  }

  @Test
  void rejectsAnyQuoteFromASnapshotThatCouldNotBeRead() {
    var unreachable = SourceSnapshot.unread(
      "snap-1", "https://example.com/gone", Instant.now(), RetrievalOutcome.UNREACHABLE
    );
    assertThat(EvidenceGrounding.window("snap-1", unreachable.text(), "anything at all")).isEmpty();
  }

  @Test
  void explainsWhyAnUngroundedAssessmentWasRefused() {
    var evidence = List.of(Evidence.fromPublicSource("snap-1", "invented capability claim", true));
    // The real caller could not build a window at all; a stale window is the adversarial case.
    var staleWindow = windowFor("work survives crashes and restarts").orElseThrow();
    var reason = EvidenceGrounding.rejectionReason(evidence, List.of(staleWindow));
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("does not appear in snapshot");
  }

  @Test
  void refusesAnAssessmentCarryingNoEvidenceAtAll() {
    var reason = EvidenceGrounding.rejectionReason(List.of(), List.of());
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("No evidence supplied");
  }

  @Test
  void refusesEvidenceCitingASnapshotThatWasNeverRetrieved() {
    var evidence = List.of(Evidence.fromPublicSource("snap-imaginary", "some text", false));
    var reason = EvidenceGrounding.rejectionReason(evidence, List.of());
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("never retrieved");
  }

  @Test
  void passesAnAssessmentWhosePassageIsReal() {
    var evidence = List.of(Evidence.fromPublicSource("snap-1", "runs as a durable process", true));
    var window = windowFor("runs as a durable process").orElseThrow();
    assertThat(EvidenceGrounding.rejectionReason(evidence, List.of(window))).isEmpty();
  }

  @Test
  void aWindowCarriesTheSurroundingContextButStaysBounded() {
    var window = windowFor("runs as a durable process").orElseThrow();
    assertThat(window.text()).contains("runs as a durable process");
    assertThat(window.text()).contains("Autonomous Agent");
    assertThat(window.text().length()).isLessThanOrEqualTo(GroundingWindow.MAX_CHARS);
  }

  @Test
  void noWindowIsCutForAQuoteThatIsNotThere() {
    // Extraction is the first check: a quote nobody can locate yields nothing to verify against.
    assertThat(windowFor("replicates across all regions automatically")).isEmpty();
  }

  @Test
  void aWindowStaysBoundedEvenForALargeSource() {
    var big = "filler ".repeat(200_000) + "the passage that matters " + "tail ".repeat(200_000);
    var snapshot = SourceSnapshot.retrieved(
      "snap-big", "https://example.com/big", Instant.now(), null, "h", big
    );
    assertThat(snapshot.text().length()).isLessThanOrEqualTo(SourceSnapshot.MAX_TEXT_CHARS);
    assertThat(snapshot.truncated()).isTrue();

    var window = EvidenceGrounding.window("snap-big", snapshot.text(), "filler filler");
    assertThat(window).isPresent();
    assertThat(window.get().text().length()).isLessThanOrEqualTo(GroundingWindow.MAX_CHARS);
  }

  @Test
  void aWindowRefusesToCarryMoreThanItsLimit() {
    assertThrows(
      IllegalArgumentException.class,
      () -> new GroundingWindow("snap-1", "x".repeat(GroundingWindow.MAX_CHARS + 1))
    );
  }

  @Test
  void aQuoteLongerThanTheWindowIsRefusedRatherThanCheckedInPart() {
    // Verifying only the head of an overlong quote would report a passage as grounded when most of
    // it was never compared to anything.
    var enormous = "word ".repeat(GroundingWindow.MAX_CHARS);
    assertThat(EvidenceGrounding.window("snap-1", enormous, enormous)).isEmpty();
  }

  @Test
  void detectsWhenEveryPassageCameFromTheFrameworksOwnPublisher() {
    var vendorOnly = List.of(Evidence.fromPublicSource("snap-1", "runs as a durable process", true));
    var mixed = List.of(
      Evidence.fromPublicSource("snap-1", "runs as a durable process", true),
      Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", false)
    );
    assertThat(EvidenceGrounding.vendorOnly(vendorOnly)).isTrue();
    assertThat(EvidenceGrounding.vendorOnly(mixed)).isFalse();
  }

  @Test
  void aGradedOutcomeCannotBeConstructedWithoutEvidence() {
    assertThrows(
      IllegalArgumentException.class,
      () -> new AssessmentOutcome.Graded(Grade.FIRST_CLASS, List.of())
    );
  }
}

package com.example.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.domain.SourceSnapshot.RetrievalOutcome;
import java.time.Instant;
import java.util.List;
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
    return new SourceSnapshot(
      "snap-1",
      "https://doc.akka.io/sdk/autonomous-agents.html",
      Instant.parse("2026-08-01T00:00:00Z"),
      null,
      "hash-1",
      DOC,
      RetrievalOutcome.RETRIEVED
    );
  }

  @Test
  void acceptsAPassageThatAppearsInTheSource() {
    var evidence = Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", true);
    assertThat(EvidenceGrounding.isGrounded(evidence, snapshot())).isTrue();
  }

  @Test
  void acceptsAPassageWhoseWhitespaceWasRewrappedByExtraction() {
    var evidence = Evidence.fromPublicSource(
      "snap-1",
      "durable process.\n   Agent and task state is persisted",
      true
    );
    assertThat(EvidenceGrounding.isGrounded(evidence, snapshot())).isTrue();
  }

  @Test
  void rejectsAPlausibleQuoteThatWasNeverInTheSource() {
    // The failure mode this check exists for: fluent, on-topic, and entirely invented.
    var evidence = Evidence.fromPublicSource(
      "snap-1",
      "Autonomous Agents replicate their state across all regions automatically",
      true
    );
    assertThat(EvidenceGrounding.isGrounded(evidence, snapshot())).isFalse();
  }

  @Test
  void rejectsAParaphraseOfSomethingTheSourceDoesSay() {
    var evidence = Evidence.fromPublicSource("snap-1", "state is saved so work survives restarts", true);
    assertThat(EvidenceGrounding.isGrounded(evidence, snapshot())).isFalse();
  }

  @Test
  void rejectsAQuoteAttributedToADifferentSnapshot() {
    var evidence = Evidence.fromPublicSource("snap-other", "work survives crashes and restarts", true);
    assertThat(EvidenceGrounding.isGrounded(evidence, snapshot())).isFalse();
  }

  @Test
  void rejectsAnyQuoteFromASnapshotThatCouldNotBeRead() {
    var unreachable = new SourceSnapshot(
      "snap-1",
      "https://example.com/gone",
      Instant.now(),
      null,
      "",
      "",
      RetrievalOutcome.UNREACHABLE
    );
    var evidence = Evidence.fromPublicSource("snap-1", "anything at all", false);
    assertThat(EvidenceGrounding.isGrounded(evidence, unreachable)).isFalse();
  }

  @Test
  void explainsWhyAnUngroundedAssessmentWasRefused() {
    var evidence = List.of(Evidence.fromPublicSource("snap-1", "invented capability claim", true));
    var reason = EvidenceGrounding.rejectionReason(evidence, List.of(snapshot()));
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("does not appear in snapshot");
  }

  @Test
  void refusesAnAssessmentCarryingNoEvidenceAtAll() {
    var reason = EvidenceGrounding.rejectionReason(List.of(), List.of(snapshot()));
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("No evidence supplied");
  }

  @Test
  void refusesEvidenceCitingASnapshotThatWasNeverRetrieved() {
    var evidence = List.of(Evidence.fromPublicSource("snap-imaginary", "some text", false));
    var reason = EvidenceGrounding.rejectionReason(evidence, List.of(snapshot()));
    assertThat(reason).isPresent();
    assertThat(reason.get()).contains("never retrieved");
  }

  @Test
  void passesAnAssessmentWhereEveryPassageIsReal() {
    var evidence = List.of(
      Evidence.fromPublicSource("snap-1", "runs as a durable process", true),
      Evidence.fromPublicSource("snap-1", "work survives crashes and restarts", true)
    );
    assertThat(EvidenceGrounding.rejectionReason(evidence, List.of(snapshot()))).isEmpty();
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
    org.junit.jupiter.api.Assertions.assertThrows(
      IllegalArgumentException.class,
      () -> new AssessmentOutcome.Graded(Grade.FIRST_CLASS, List.of())
    );
  }
}

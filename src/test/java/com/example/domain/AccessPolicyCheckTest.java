package com.example.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.domain.AccessPolicyCheck.Decision.Verdict;
import com.example.domain.SourceRef.AccessPolicy;
import com.example.domain.SourceRef.SourceKind;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AccessPolicyCheckTest {

  private static final Instant NOW = Instant.parse("2026-08-17T12:00:00Z");

  @Test
  void allowsAnOrdinarySource() {
    var source = SourceRef.of("https://doc.akka.io/sdk/agents.html", SourceKind.DOCUMENTATION);
    assertThat(AccessPolicyCheck.decide(source, Map.of(), NOW).allowed()).isTrue();
  }

  @Test
  void refusesASourceThatDisallowsAutomatedRetrieval() {
    var source = new SourceRef(
      "https://example.com/docs",
      SourceKind.DOCUMENTATION,
      AccessPolicy.excluded("robots.txt disallows /docs")
    );
    var decision = AccessPolicyCheck.decide(source, Map.of(), NOW);
    assertThat(decision.verdict()).isEqualTo(Verdict.REFUSE);
    assertThat(decision.reason()).contains("robots.txt");
  }

  @Test
  void defersWhenTheHostWasFetchedTooRecently() {
    var source = SourceRef.of("https://doc.akka.io/a", SourceKind.DOCUMENTATION);
    var recent = Map.of("doc.akka.io", NOW.minus(Duration.ofMillis(500)));
    assertThat(AccessPolicyCheck.decide(source, recent, NOW).verdict()).isEqualTo(Verdict.DEFER);
  }

  @Test
  void allowsOnceTheIntervalHasElapsed() {
    var source = SourceRef.of("https://doc.akka.io/a", SourceKind.DOCUMENTATION);
    var earlier = Map.of("doc.akka.io", NOW.minus(Duration.ofSeconds(30)));
    assertThat(AccessPolicyCheck.decide(source, earlier, NOW).allowed()).isTrue();
  }

  @Test
  void rateLimitsPerHostRatherThanGlobally() {
    var other = SourceRef.of("https://langchain.com/docs", SourceKind.DOCUMENTATION);
    var recent = Map.of("doc.akka.io", NOW);
    assertThat(AccessPolicyCheck.decide(other, recent, NOW).allowed()).isTrue();
  }

  @Test
  void deferringIsDistinctFromRefusing() {
    // A deferral should be retried; a refusal is a standing decision that belongs in coverage
    // reporting. Collapsing them would either hammer a host or silently drop a readable source.
    var source = SourceRef.of("https://doc.akka.io/a", SourceKind.DOCUMENTATION);
    var deferred = AccessPolicyCheck.decide(source, Map.of("doc.akka.io", NOW), NOW);
    var refused = AccessPolicyCheck.decide(
      new SourceRef("https://doc.akka.io/a", SourceKind.DOCUMENTATION, AccessPolicy.excluded("terms")),
      Map.of(),
      NOW
    );
    assertThat(deferred.verdict()).isNotEqualTo(refused.verdict());
  }

  @Test
  void refusesAMalformedUrlRatherThanAttemptingIt() {
    var source = SourceRef.of("not a url at all", SourceKind.ARTICLE);
    assertThat(AccessPolicyCheck.decide(source, Map.of(), NOW).verdict()).isEqualTo(Verdict.REFUSE);
  }
}

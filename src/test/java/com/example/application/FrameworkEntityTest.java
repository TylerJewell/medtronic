package com.example.application;

import static org.assertj.core.api.Assertions.assertThat;

import akka.javasdk.testkit.EventSourcedTestKit;
import com.example.domain.Framework.State;
import com.example.domain.FrameworkEvent;
import com.example.domain.SourceRef;
import com.example.domain.SourceRef.SourceKind;
import org.junit.jupiter.api.Test;

class FrameworkEntityTest {

  private static final FrameworkEntity.ProposeCommand PROPOSAL =
    new FrameworkEntity.ProposeCommand(
      "Akka Autonomous Agents",
      "Akka",
      "A durable-process agent runtime in the same problem space as DeepAgents.",
      "snap-1",
      "agentic frameworks",
      true
    );

  @Test
  void aProposalStartsAwaitingADecision() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    var result = testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    assertThat(result.isError()).isFalse();
    assertThat(result.getNextEventOfType(FrameworkEvent.FrameworkProposed.class)).isNotNull();
    assertThat(testKit.getState().state()).isEqualTo(State.PROPOSED);
    assertThat(testKit.getState().relatedToThisSystem()).isTrue();
  }

  @Test
  void refusesAProposalThatDoesNotSayWhyTheFrameworkIsInScope() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    var result = testKit
      .method(FrameworkEntity::propose)
      .invoke(new FrameworkEntity.ProposeCommand("X", "Y", "  ", "snap", "topic", false));

    assertThat(result.isError()).isTrue();
  }

  @Test
  void refusesToTrackAFrameworkWithNothingToRead() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    var result = testKit.method(FrameworkEntity::accept).invoke();

    assertThat(result.isError()).isTrue();
    assertThat(result.getError()).contains("source");
  }

  @Test
  void tracksAFrameworkOnceItHasASource() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);
    testKit
      .method(FrameworkEntity::addSource)
      .invoke(SourceRef.of("https://doc.akka.io/sdk/autonomous-agents.html", SourceKind.DOCUMENTATION));

    var result = testKit.method(FrameworkEntity::accept).invoke();

    assertThat(result.isError()).isFalse();
    assertThat(testKit.getState().state()).isEqualTo(State.TRACKED);
  }

  @Test
  void refusesARejectionWithNoReason() {
    // The reason is what stops the candidate resurfacing on the next discovery run.
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    var result = testKit.method(FrameworkEntity::reject).invoke("   ");

    assertThat(result.isError()).isTrue();
    assertThat(testKit.getState().state()).isEqualTo(State.PROPOSED);
  }

  @Test
  void keepsTheReasonWhenACandidateIsDeclined() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    testKit.method(FrameworkEntity::reject).invoke("Not a framework — it is a hosted product.");

    assertThat(testKit.getState().state()).isEqualTo(State.REJECTED);
    assertThat(testKit.getState().stateReason()).contains("hosted product");
  }

  @Test
  void archivingKeepsTheFrameworkAndItsReason() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);
    testKit
      .method(FrameworkEntity::addSource)
      .invoke(SourceRef.of("https://doc.akka.io/x", SourceKind.DOCUMENTATION));
    testKit.method(FrameworkEntity::accept).invoke();

    testKit.method(FrameworkEntity::archive).invoke("Repository archived upstream in June 2026.");

    var state = testKit.getState();
    assertThat(state.state()).isEqualTo(State.ARCHIVED);
    assertThat(state.exists()).isTrue();
    assertThat(state.stateReason()).contains("archived upstream");
  }

  @Test
  void proposingTwiceIsHarmless() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);
    var result = testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    assertThat(result.isError()).isFalse();
    assertThat(result.getAllEvents()).isEmpty();
  }

  @Test
  void recognisesAVendorUrlFromThePublisherName() {
    var testKit = EventSourcedTestKit.of(FrameworkEntity::new);
    testKit.method(FrameworkEntity::propose).invoke(PROPOSAL);

    var framework = testKit.getState();
    assertThat(framework.isVendorUrl("https://doc.akka.io/sdk/agents.html")).isTrue();
    assertThat(framework.isVendorUrl("https://infoworld.com/review")).isFalse();
  }
}

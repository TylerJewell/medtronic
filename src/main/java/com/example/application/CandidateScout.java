package com.example.application;

import akka.javasdk.agent.autonomous.AgentDefinition;
import akka.javasdk.agent.autonomous.AutonomousAgent;
import akka.javasdk.agent.autonomous.capability.TaskAcceptance;
import akka.javasdk.annotations.Component;
import akka.javasdk.client.ComponentClient;

/**
 * Looks for what the watchlist is missing.
 *
 * <p>This agent exists because of a specific failure: a researcher compared frameworks for weeks
 * and never encountered one that belonged in the comparison, since a hand-built candidate list can
 * only contain what its author already knew. Everything else the system does is downstream of the
 * candidate list being right.
 */
@Component(
  id = "candidate-scout",
  description = """
    Finds software frameworks in a stated problem space that are missing from an existing \
    watchlist, and substantiates each with a documentation source that can actually be retrieved. \
    Produces proposals for a researcher to accept or decline.\
    """
)
public class CandidateScout extends AutonomousAgent {

  private final ComponentClient componentClient;

  public CandidateScout(ComponentClient componentClient) {
    this.componentClient = componentClient;
  }

  @Override
  public AgentDefinition definition() {
    var retrieval = new RetrievalTools(componentClient);
    return define()
      .instructions(
        """
        Start by calling listKnownFrameworks. Everything already there — including anything \
        previously declined — is out of scope.

        Then work outward from the topic rather than from the watchlist. The frameworks worth \
        finding are the ones nobody thought to look for, so a list that merely resembles what is \
        already tracked has failed even if every entry is real.

        Cover the space deliberately: the well-known open-source projects, the ones published by \
        infrastructure and cloud vendors, the ones from JVM and enterprise ecosystems rather than \
        only Python, and the runtimes that offer durable execution for agents rather than only \
        prompt orchestration. Ecosystems outside the obvious one are where the gaps usually are.

        For each candidate, call proposeCandidate with its real documentation URL. The tool \
        retrieves that URL and refuses the proposal if it cannot be read — a name you recall \
        without a source that resolves is not a finding.

        Propose generously. A researcher declines an unsuitable candidate in seconds; a candidate \
        never proposed is invisible, and that is the failure this task exists to prevent.\
        """
      )
      .capability(TaskAcceptance.of(ResearchTasks.DISCOVER_CANDIDATES).maxIterationsPerTask(20))
      .tools(retrieval, new DiscoveryTools(componentClient, retrieval));
  }
}

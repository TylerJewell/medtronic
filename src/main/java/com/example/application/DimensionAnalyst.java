package com.example.application;

import akka.javasdk.agent.autonomous.AgentDefinition;
import akka.javasdk.agent.autonomous.AutonomousAgent;
import akka.javasdk.agent.autonomous.capability.TaskAcceptance;
import akka.javasdk.annotations.Component;
import akka.javasdk.client.ComponentClient;

/**
 * Studies one framework on one dimension and nothing else.
 *
 * <p>The narrow scope is deliberate. An analyst asked only "does this framework survive a restart"
 * reads the persistence documentation closely; the same model asked ten questions at once reads all
 * ten shallowly. It is also why analysts never see each other's conclusions — an analyst that knows
 * what a peer decided anchors on it, and disagreement between sources stops surfacing.
 */
@Component(
  id = "dimension-analyst",
  description = """
    Determines how one software framework handles one specific capability, by reading that \
    project's own documentation and quoting the passages that settle the question. Produces a \
    graded conclusion backed by verbatim evidence, or an explicit statement that the available \
    sources do not answer it.\
    """
)
public class DimensionAnalyst extends AutonomousAgent {

  private final ComponentClient componentClient;

  public DimensionAnalyst(ComponentClient componentClient) {
    this.componentClient = componentClient;
  }

  @Override
  public AgentDefinition definition() {
    return define()
      .instructions(
        """
        Work one dimension of one framework at a time.

        Fetch the framework's own documentation with fetchSource before forming any view. Read \
        what it actually says. Then record your conclusion with the passages that support it, \
        copied exactly as they appeared in the fetched text — not paraphrased, not tidied up.

        A passage you cannot find in fetched text is not evidence, and recording will refuse it. \
        When that happens, either locate the real passage or record the dimension as unknown.

        Reporting a dimension as unknown is a correct and useful outcome. A reader can act on \
        "the documentation does not say"; a reader cannot act on a confident grade that turns out \
        to rest on nothing. Grade only what the sources settle.

        Distinguish a source that did not address the dimension from a source you could not read, \
        and record them with the tool that matches.\
        """
      )
      .capability(TaskAcceptance.of(ResearchTasks.ASSESS_DIMENSION).maxIterationsPerTask(8))
      .tools(new RetrievalTools(componentClient), new AssessmentTools(componentClient));
  }
}

package com.example.application;

import akka.javasdk.agent.autonomous.AgentDefinition;
import akka.javasdk.agent.autonomous.AutonomousAgent;
import akka.javasdk.agent.autonomous.capability.Delegation;
import akka.javasdk.agent.autonomous.capability.TaskAcceptance;
import akka.javasdk.annotations.Component;

/**
 * Covers one framework across the whole rubric by handing each dimension to its own analyst.
 *
 * <p>Delegation rather than a loop: workers run in parallel, each with a context containing only
 * its own question, and this coordinator sees their typed results rather than their reasoning. The
 * isolation is what keeps ten assessments independent instead of ten variations on whatever the
 * first one concluded.
 */
@Component(
  id = "framework-researcher",
  description = """
    Produces a complete profile of one software framework against every criterion in the shared \
    evaluation rubric, by assigning each criterion to a specialist and collecting their findings. \
    Reports which criteria were settled, which remain unknown, and which could not be completed.\
    """
)
public class FrameworkResearcher extends AutonomousAgent {

  @Override
  public AgentDefinition definition() {
    return define()
      .instructions(
        """
        You are given one framework and the list of rubric dimensions to cover.

        Assign every dimension in the list. Do not skip one because you expect the answer, and do \
        not merge two because they seem related — the comparison is only valid if every framework \
        is judged on identical criteria.

        A dimension that comes back unknown has been covered. Record it as such and move on. A \
        dimension whose analyst failed has not been covered; report it as a failure so it can be \
        retried, rather than presenting the profile as complete.

        Summarize which dimensions were assessed, which are unknown, and which failed. Draw no \
        conclusions of your own about the framework — your workers hold the evidence, and a \
        judgement made here would rest on none.\
        """
      )
      .capability(TaskAcceptance.of(ResearchTasks.RESEARCH_FRAMEWORK).maxIterationsPerTask(15))
      .capability(Delegation.to(DimensionAnalyst.class).maxParallelWorkers(4));
  }
}

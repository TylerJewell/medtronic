package com.example.application;

import com.example.domain.Rubric.Dimension;
import java.util.List;

/**
 * The criteria shipped as rubric version 1.
 *
 * <p>Each definition is written as a question a careful reader could answer from a project's
 * documentation, because it is handed verbatim to the analyst studying that dimension. A label like
 * "observability" would let two analysts assess two different things and call the result a
 * comparison.
 *
 * <p>Regulated-industry criteria — auditability of agent decisions, data residency, validation
 * evidence, on-premises deployability — arrive as a later version. Adding them is a change to this
 * list, not to any code that reads it.
 */
public final class RubricSeed {

  private RubricSeed() {}

  public static List<Dimension> version1() {
    return List.of(
      Dimension.of(
        "durable-execution",
        "Durable execution",
        "Does work in progress survive a process crash or restart, resuming where it left off, "
        + "without the application author writing the checkpointing? Cite the mechanism, not the claim."
      ),
      Dimension.of(
        "multi-agent-coordination",
        "Multi-agent coordination",
        "What coordination between agents does the framework provide as a first-class construct — "
        + "delegation, handoff, teams, moderation — as opposed to leaving it to application code?"
      ),
      Dimension.of(
        "state-persistence",
        "State persistence",
        "How is agent and conversation state stored, and by whom? Is persistence built in, "
        + "delegated to an external store the user configures, or absent?"
      ),
      Dimension.of(
        "typed-results",
        "Typed results",
        "Can a unit of work declare a result schema the framework validates, or are results "
        + "free-form text the caller must parse?"
      ),
      Dimension.of(
        "observability",
        "Observability",
        "What can an operator see of a running agent — traces, per-step logs, token accounting, "
        + "an interaction record — without adding instrumentation themselves?"
      ),
      Dimension.of(
        "tool-integration",
        "Tool integration",
        "How does an agent call external tools, and is there support for a standard protocol such "
        + "as MCP as well as in-process functions?"
      ),
      Dimension.of(
        "deployment-model",
        "Deployment model",
        "What does running this in production require — a managed service, a self-hosted runtime, "
        + "or a library in the user's own process? Can it run on-premises?"
      ),
      Dimension.of(
        "language-support",
        "Language support",
        "Which languages have a supported, documented SDK, as opposed to a community port?"
      ),
      Dimension.of(
        "licensing",
        "Licensing",
        "Under what license is the framework distributed, and are any components under a different "
        + "or commercial license?"
      ),
      Dimension.of(
        "maturity",
        "Maturity",
        "What evidence exists of production use, release cadence, and API stability? Treat maturity "
        + "as its own rating rather than discounting the other dimensions for it."
      )
    );
  }
}

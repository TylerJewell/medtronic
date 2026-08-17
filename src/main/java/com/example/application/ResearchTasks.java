package com.example.application;

import akka.javasdk.agent.task.Task;
import java.util.List;

/**
 * The units of investigative work, and what each one must produce.
 *
 * <p>Tasks rather than plain method calls because each has a durable identity, a typed result, and
 * a lifecycle that outlives the process working on it — which is what lets research survive a
 * restart and lets one framework's failure leave the others untouched.
 */
public final class ResearchTasks {

  private ResearchTasks() {}

  /** One framework, one dimension. The narrowest unit that still contains a complete question. */
  public static final Task<DimensionFinding> ASSESS_DIMENSION = Task
    .name("AssessDimension")
    .description(
      "Assess one framework on one rubric dimension, grounding every claim in a quoted passage "
      + "from a source that was actually retrieved."
    )
    .resultConformsTo(DimensionFinding.class);

  /** One framework across the whole rubric, decomposed into per-dimension subtasks. */
  public static final Task<FrameworkResearchSummary> RESEARCH_FRAMEWORK = Task
    .name("ResearchFramework")
    .description("Assess one framework across every active dimension of the rubric.")
    .resultConformsTo(FrameworkResearchSummary.class);

  /** Frameworks the watchlist is missing. */
  public static final Task<CandidateFindings> DISCOVER_CANDIDATES = Task
    .name("DiscoverCandidates")
    .description(
      "Find frameworks in the stated problem space that are absent from the watchlist, and "
      + "substantiate each with a retrievable source."
    )
    .resultConformsTo(CandidateFindings.class);

  /**
   * What an analyst concluded.
   *
   * @param recorded whether the conclusion was accepted; false means the grounding check refused it
   * @param note the refusal reason, or a short summary
   */
  public record DimensionFinding(
    String frameworkId,
    String dimensionId,
    String conclusion,
    boolean recorded,
    String note
  ) {}

  public record FrameworkResearchSummary(
    String frameworkId,
    List<String> assessedDimensions,
    List<String> unknownDimensions,
    List<String> failures
  ) {}

  public record CandidateFindings(List<Candidate> candidates) {}

  /**
   * A proposed addition to the watchlist.
   *
   * @param snapshotId the source that was retrieved to substantiate it; a proposal without one is
   *     a recollection rather than a finding
   */
  public record Candidate(
    String frameworkId,
    String displayName,
    String publisher,
    String rationale,
    String sourceUrl,
    String snapshotId
  ) {}
}

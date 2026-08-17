package com.example.application;

import akka.javasdk.annotations.FunctionTool;
import akka.javasdk.client.ComponentClient;
import com.example.domain.AssessmentOutcome;
import com.example.domain.Evidence;
import com.example.domain.EvidenceGrounding;
import com.example.domain.Grade;
import com.example.domain.GroundingWindow;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The only way a conclusion becomes a recorded assessment.
 *
 * <p>Every attempt goes through the grounding check in {@link AssessmentEntity}. When it refuses,
 * the reason is returned to the model as ordinary tool output rather than raised as an error: being
 * told "that passage is not in the source" is a normal step in the loop, after which the model
 * either finds a real passage or concludes the dimension is unknown. Both are acceptable outcomes.
 * A confident, unsupported grade is not.
 */
public class AssessmentTools {

  private static final Logger logger = LoggerFactory.getLogger(AssessmentTools.class);

  private final ComponentClient componentClient;

  public AssessmentTools(ComponentClient componentClient) {
    this.componentClient = componentClient;
  }

  @FunctionTool(
    description = "Record a graded conclusion for one framework on one dimension. Supply one or "
      + "more quoted passages, each with the snapshot id it came from, copied verbatim from text "
      + "returned by fetchSource. Grade must be ABSENT, PARTIAL, SUPPORTED or FIRST_CLASS. "
      + "Returns an explanation if the evidence does not hold up."
  )
  public String recordGrade(
    String frameworkId,
    String dimensionId,
    String grade,
    List<String> snapshotIds,
    List<String> quotes
  ) {
    if (snapshotIds == null || quotes == null || snapshotIds.size() != quotes.size()) {
      return "REJECTED: supply one snapshot id for each quote, in the same order.";
    }
    if (quotes.isEmpty()) {
      return "REJECTED: a grade needs at least one quoted passage. If no source addresses this "
        + "dimension, call recordUnknown instead.";
    }

    Grade parsed;
    try {
      parsed = Grade.valueOf(grade.trim().toUpperCase().replace('-', '_').replace(' ', '_'));
    } catch (IllegalArgumentException e) {
      return "REJECTED: '" + grade + "' is not a grade. Use ABSENT, PARTIAL, SUPPORTED or FIRST_CLASS.";
    }

    var framework = componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::get)
      .invoke();

    var windows = new ArrayList<GroundingWindow>();
    var evidence = new ArrayList<Evidence>();
    for (var i = 0; i < quotes.size(); i++) {
      var snapshotId = snapshotIds.get(i);
      var snapshot = componentClient
        .forKeyValueEntity(snapshotId)
        .method(SourceSnapshotEntity::get)
        .invoke();
      if (snapshot == null) {
        return "REJECTED: snapshot '" + snapshotId + "' was never retrieved. Fetch the source "
          + "with fetchSource first and quote from what it returns.";
      }
      var window = windowFor(snapshot, quotes.get(i));
      if (window.isEmpty()) {
        return notInSource(snapshot, quotes.get(i));
      }
      windows.add(window.get());
      try {
        evidence.add(
          Evidence.fromPublicSource(snapshotId, quotes.get(i), framework.isVendorUrl(snapshot.url()))
        );
      } catch (IllegalArgumentException e) {
        return "REJECTED: " + e.getMessage();
      }
    }

    var independentAvailable = framework
      .sources()
      .stream()
      .anyMatch(s -> !framework.isVendorUrl(s.url()));

    return record(
      frameworkId,
      dimensionId,
      new AssessmentOutcome.Graded(parsed, evidence),
      windows,
      independentAvailable
    );
  }

  @FunctionTool(
    description = "Record that no retrieved source addresses this dimension for this framework. "
      + "Use this rather than guessing a grade — an honest gap is a usable finding."
  )
  public String recordUnknown(String frameworkId, String dimensionId) {
    return record(
      frameworkId, dimensionId, new AssessmentOutcome.UnknownNoSource(), List.of(), false
    );
  }

  @FunctionTool(
    description = "Record that the sources for this dimension could not be read. This is distinct "
      + "from no source addressing the dimension, and is reported differently."
  )
  public String recordInaccessible(String frameworkId, String dimensionId, String reason) {
    return record(
      frameworkId,
      dimensionId,
      new AssessmentOutcome.UnknownInaccessible(
        reason == null || reason.isBlank() ? "source could not be retrieved" : reason
      ),
      List.of(),
      false
    );
  }

  @FunctionTool(
    description = "Record that retrieved sources contradict each other on this dimension. Supply "
      + "the conflicting passages with their snapshot ids. Both are kept; neither is chosen."
  )
  public String recordContradiction(
    String frameworkId,
    String dimensionId,
    List<String> snapshotIds,
    List<String> quotes
  ) {
    if (snapshotIds == null || quotes == null || quotes.size() < 2
        || snapshotIds.size() != quotes.size()) {
      return "REJECTED: a contradiction needs at least two quoted passages, each with its snapshot id.";
    }
    var framework = componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::get)
      .invoke();

    var windows = new ArrayList<GroundingWindow>();
    var evidence = new ArrayList<Evidence>();
    for (var i = 0; i < quotes.size(); i++) {
      var snapshot = componentClient
        .forKeyValueEntity(snapshotIds.get(i))
        .method(SourceSnapshotEntity::get)
        .invoke();
      if (snapshot == null) {
        return "REJECTED: snapshot '" + snapshotIds.get(i) + "' was never retrieved.";
      }
      var window = windowFor(snapshot, quotes.get(i));
      if (window.isEmpty()) {
        return notInSource(snapshot, quotes.get(i));
      }
      windows.add(window.get());
      evidence.add(
        Evidence.fromPublicSource(
          snapshotIds.get(i), quotes.get(i), framework.isVendorUrl(snapshot.url())
        )
      );
    }
    return record(
      frameworkId, dimensionId, new AssessmentOutcome.Contradicted(evidence), windows, false
    );
  }

  private String record(
    String frameworkId,
    String dimensionId,
    AssessmentOutcome outcome,
    List<GroundingWindow> windows,
    boolean independentAvailable
  ) {
    var rubric = componentClient
      .forEventSourcedEntity(RubricEntity.ID)
      .method(RubricEntity::get)
      .invoke();

    try {
      componentClient
        .forEventSourcedEntity(assessmentId(frameworkId, dimensionId))
        .method(AssessmentEntity::record)
        .invoke(
          new AssessmentEntity.RecordCommand(
            frameworkId,
            dimensionId,
            rubric.version(),
            outcome,
            windows,
            null,
            independentAvailable
          )
        );
      return "RECORDED: " + outcome.display();
    } catch (RuntimeException e) {
      // The entity refused. The reason is the useful part — hand it back so the model can act on it.
      logger.info("assessment refused for {}:{} — {}", frameworkId, dimensionId, e.getMessage());
      return "REJECTED: " + e.getMessage();
    }
  }

  /**
   * Cuts the bounded slice of stored text that contains the quote.
   *
   * <p>The window is derived from the snapshot the service retrieved, never from anything the model
   * supplied, so a quote that was invented produces no window at all. The entity then re-checks the
   * quote against the window it receives, which keeps the refusal at the component boundary while
   * the payload stays small.
   */
  private java.util.Optional<GroundingWindow> windowFor(
    com.example.domain.SourceSnapshot snapshot,
    String quote
  ) {
    if (!snapshot.readable()) return java.util.Optional.empty();
    return EvidenceGrounding.window(snapshot.snapshotId(), snapshot.text(), quote);
  }

  /** Explains a missing passage, distinguishing a truncated page from an invented quote. */
  private static String notInSource(com.example.domain.SourceSnapshot snapshot, String quote) {
    if (!snapshot.readable()) {
      return "REJECTED: snapshot '" + snapshot.snapshotId() + "' could not be read, so nothing can "
        + "be quoted from it. Use recordInaccessible for this dimension.";
    }
    if (snapshot.truncated()) {
      return "REJECTED: that passage is not in the stored text of '" + snapshot.snapshotId()
        + "'. That page was longer than the storage limit and was kept only up to the cut-off, so "
        + "quote from earlier in the page, or use a more specific source URL.";
    }
    return "REJECTED: that passage does not appear in snapshot '" + snapshot.snapshotId()
      + "'. Quote the source verbatim rather than paraphrasing or summarizing it.";
  }

  public static String assessmentId(String frameworkId, String dimensionId) {
    return frameworkId + ":" + dimensionId;
  }
}

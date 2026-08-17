package com.example.application;

import akka.javasdk.annotations.FunctionTool;
import akka.javasdk.client.ComponentClient;
import com.example.domain.Framework;
import com.example.domain.SourceRef;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Lets the scout see what is already tracked, and add what is not.
 *
 * <p>A proposal is only accepted once its source has actually been retrieved. Without that, the
 * scout would be proposing from recollection, and a watchlist built from a model's memory of which
 * projects exist reproduces the blind spot this system was built to close — just faster.
 */
public class DiscoveryTools {

  private final ComponentClient componentClient;
  private final RetrievalTools retrieval;

  public DiscoveryTools(ComponentClient componentClient, RetrievalTools retrieval) {
    this.componentClient = componentClient;
    this.retrieval = retrieval;
  }

  @FunctionTool(
    description = "List the frameworks already on the watchlist, including ones previously "
      + "declined, so you do not propose them again."
  )
  public String listKnownFrameworks() {
    var rows = componentClient.forView().method(FrameworkDirectoryView::all).invoke().frameworks();
    if (rows.isEmpty()) return "The watchlist is empty.";
    return rows
      .stream()
      .map(r -> r.displayName() + " [" + r.state().toLowerCase() + "]"
        + (r.stateReason() == null ? "" : " — " + r.stateReason()))
      .collect(Collectors.joining("\n"));
  }

  @FunctionTool(
    description = "Propose a framework for the watchlist. Give its documentation URL; the tool "
      + "retrieves it and refuses the proposal if it cannot be read. A researcher decides whether "
      + "to accept."
  )
  public String proposeCandidate(
    String frameworkId,
    String displayName,
    String publisher,
    String rationale,
    String documentationUrl,
    String topic
  ) {
    if (frameworkId == null || frameworkId.isBlank()) {
      return "REJECTED: a candidate needs a short hyphenated id, such as 'langgraph'.";
    }
    if (rationale == null || rationale.isBlank()) {
      return "REJECTED: say why this framework belongs in the comparison.";
    }

    var existing = componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::get)
      .invoke();
    if (existing.exists()) {
      return "ALREADY KNOWN: " + displayName + " is already " + existing.state().name().toLowerCase()
        + ". Propose something else.";
    }

    var fetched = retrieval.fetchSource(documentationUrl);
    if (!fetched.startsWith("snapshotId=")) {
      return "REJECTED: " + documentationUrl + " could not be retrieved, so this proposal has "
        + "nothing behind it. Give a documentation URL that resolves.";
    }
    var snapshotId = fetched.substring("snapshotId=".length(), fetched.indexOf('\n'));

    componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::propose)
      .invoke(
        new FrameworkEntity.ProposeCommand(
          displayName,
          publisher,
          rationale,
          snapshotId,
          topic == null ? "agentic frameworks" : topic,
          relatedToThisSystem(publisher, documentationUrl)
        )
      );

    componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::addSource)
      .invoke(SourceRef.of(documentationUrl, SourceRef.SourceKind.DOCUMENTATION));

    return "PROPOSED: " + displayName + " is now awaiting a researcher's decision.";
  }

  /**
   * Flags a candidate built on the same technology as this system, so the console can disclose the
   * relationship wherever that framework is rated.
   */
  private static boolean relatedToThisSystem(String publisher, String url) {
    var haystack = ((publisher == null ? "" : publisher) + " " + (url == null ? "" : url))
      .toLowerCase();
    return haystack.contains("akka");
  }

  List<Framework.State> statesConsideredKnown() {
    return List.of(
      Framework.State.PROPOSED, Framework.State.TRACKED,
      Framework.State.REJECTED, Framework.State.ARCHIVED
    );
  }
}

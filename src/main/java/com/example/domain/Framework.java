package com.example.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A candidate under evaluation, and the record of how it came to be one.
 *
 * <p>{@code proposal} is populated only while the framework is {@link State#PROPOSED}. It is kept
 * inside the framework rather than as its own entity because it has no life after the decision.
 */
public record Framework(
  String frameworkId,
  String displayName,
  Set<String> aliases,
  String publisher,
  State state,
  String stateReason,
  List<SourceRef> sources,
  Proposal proposal,
  boolean relatedToThisSystem
) {

  public Framework {
    aliases = Set.copyOf(aliases == null ? Set.of() : aliases);
    sources = List.copyOf(sources == null ? List.of() : sources);
  }

  public static Framework empty() {
    return new Framework(null, null, Set.of(), null, null, null, List.of(), null, false);
  }

  public boolean exists() {
    return frameworkId != null;
  }

  public Framework withSource(SourceRef source) {
    if (sources.stream().anyMatch(s -> s.url().equals(source.url()))) return this;
    var next = new ArrayList<>(sources);
    next.add(source);
    return new Framework(
      frameworkId, displayName, aliases, publisher, state, stateReason, next, proposal,
      relatedToThisSystem
    );
  }

  public Framework transitionTo(State next, String reason) {
    return new Framework(
      frameworkId, displayName, aliases, publisher, next, reason, sources,
      next == State.PROPOSED ? proposal : null, relatedToThisSystem
    );
  }

  /**
   * Whether a source's host belongs to this framework's publisher. Drives the vendor-sourced flag on
   * evidence, which in turn stops a rating resting solely on the vendor's own description of itself.
   */
  public boolean isVendorUrl(String url) {
    if (publisher == null || url == null) return false;
    var token = publisher.toLowerCase().replaceAll("[^a-z0-9]", "");
    if (token.isEmpty()) return false;
    return url.toLowerCase().replaceAll("[^a-z0-9]", "").contains(token);
  }

  public enum State {
    /** Discovered, awaiting a researcher's decision. */
    PROPOSED,
    /** Under active assessment and monitoring. */
    TRACKED,
    /** Declined, with the reason retained so it is not proposed again. */
    REJECTED,
    /** Abandoned or absorbed. Retained and visible, because that is itself a finding. */
    ARCHIVED
  }

  /** Why a discovered framework is worth a researcher's attention. */
  public record Proposal(String rationale, String supportingSnapshotId, Instant proposedAt, String topic) {
    public Proposal {
      if (rationale == null || rationale.isBlank()) {
        throw new IllegalArgumentException("a proposal must say why the framework is in scope");
      }
    }
  }
}

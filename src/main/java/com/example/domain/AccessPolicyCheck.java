package com.example.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Decides whether a source may be fetched, before anything is fetched.
 *
 * <p>Two rules, both applied ahead of the request rather than in response to a failure: a host may
 * disallow automated retrieval, and a host may not be hammered. Deciding beforehand is what makes
 * "we chose not to read this" a recordable fact rather than an error indistinguishable from a
 * network problem.
 */
public final class AccessPolicyCheck {

  /** Minimum spacing between requests to one host. */
  public static final Duration MIN_INTERVAL_PER_HOST = Duration.ofSeconds(2);

  private AccessPolicyCheck() {}

  public static Decision decide(
    SourceRef source,
    Map<String, Instant> lastFetchPerHost,
    Instant now
  ) {
    if (!source.retrievable()) {
      return Decision.refuse(source.policy().exclusionReason());
    }
    var host = hostOf(source.url());
    if (host == null) {
      return Decision.refuse("Malformed source URL");
    }
    var last = lastFetchPerHost.get(host);
    if (last != null && last.plus(MIN_INTERVAL_PER_HOST).isAfter(now)) {
      return Decision.defer("Rate limit for " + host + " not yet elapsed");
    }
    return Decision.allow();
  }

  public static String hostOf(String url) {
    try {
      var host = java.net.URI.create(url).getHost();
      return host == null ? null : host.toLowerCase();
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  /**
   * Three outcomes, not two. Deferring is temporary and the source should be retried; refusing is a
   * standing decision that belongs in coverage reporting.
   */
  public record Decision(Verdict verdict, String reason) {
    public static Decision allow() {
      return new Decision(Verdict.ALLOW, null);
    }

    public static Decision defer(String reason) {
      return new Decision(Verdict.DEFER, reason);
    }

    public static Decision refuse(String reason) {
      return new Decision(Verdict.REFUSE, reason);
    }

    public boolean allowed() {
      return verdict == Verdict.ALLOW;
    }

    public enum Verdict {
      ALLOW,
      DEFER,
      REFUSE
    }
  }
}

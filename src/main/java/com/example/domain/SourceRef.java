package com.example.domain;

/**
 * The address of a place worth reading about a framework, and whether we are permitted to read it.
 *
 * @param url canonical location
 * @param kind what sort of source it is, which shapes how much weight its claims carry
 * @param policy whether retrieval is allowed, and if not, why
 */
public record SourceRef(String url, SourceKind kind, AccessPolicy policy) {

  public SourceRef {
    if (url == null || url.isBlank()) {
      throw new IllegalArgumentException("a source needs a url");
    }
    if (kind == null) throw new IllegalArgumentException("a source needs a kind");
    if (policy == null) policy = AccessPolicy.allowed();
  }

  public static SourceRef of(String url, SourceKind kind) {
    return new SourceRef(url, kind, AccessPolicy.allowed());
  }

  public boolean retrievable() {
    return policy.permitted();
  }

  public enum SourceKind {
    DOCUMENTATION,
    RELEASE_NOTES,
    REPOSITORY,
    ARTICLE
  }

  /**
   * Whether this system may retrieve a source. A refusal is recorded rather than silently skipped,
   * because a source we chose not to read and a source that said nothing are different facts about
   * the state of the evidence.
   */
  public record AccessPolicy(boolean permitted, String exclusionReason) {
    public static AccessPolicy allowed() {
      return new AccessPolicy(true, null);
    }

    public static AccessPolicy excluded(String reason) {
      if (reason == null || reason.isBlank()) {
        throw new IllegalArgumentException("an exclusion must state its reason");
      }
      return new AccessPolicy(false, reason);
    }
  }
}

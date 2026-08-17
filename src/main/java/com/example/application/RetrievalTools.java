package com.example.application;

import akka.javasdk.annotations.FunctionTool;
import akka.javasdk.client.ComponentClient;
import com.example.domain.AccessPolicyCheck;
import com.example.domain.SourceRef;
import com.example.domain.SourceSnapshot;
import com.example.domain.SourceSnapshot.RetrievalOutcome;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads sources on the model's behalf, and stores what was read before the model sees it.
 *
 * <p>The ordering is the whole point. The text is retrieved, hashed, and persisted first; only then
 * is any of it shown to the model. That is what later allows a quoted passage to be checked against
 * the exact bytes it was supposedly drawn from. A tool that let the model supply the source text
 * would make the grounding check a formality.
 */
public class RetrievalTools {

  private static final Logger logger = LoggerFactory.getLogger(RetrievalTools.class);

  /** How much of a page is handed to the model. The full text is stored regardless. */
  private static final int MODEL_EXCERPT_LIMIT = 20_000;

  private final ComponentClient componentClient;
  private final HttpClient httpClient;
  private final Map<String, Instant> lastFetchPerHost = new ConcurrentHashMap<>();

  public RetrievalTools(ComponentClient componentClient) {
    this.componentClient = componentClient;
    this.httpClient = HttpClient
      .newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build();
  }

  @FunctionTool(
    description = "Retrieve a documentation page or article and return its text along with a "
      + "snapshot id. Quote only from text returned by this tool; passages that did not come from "
      + "a retrieved snapshot are rejected when recording an assessment."
  )
  public String fetchSource(String url) {
    var source = SourceRef.of(url, SourceRef.SourceKind.DOCUMENTATION);
    var decision = AccessPolicyCheck.decide(source, lastFetchPerHost, Instant.now());

    if (decision.verdict() == AccessPolicyCheck.Decision.Verdict.REFUSE) {
      var snapshot = failedSnapshot(url, RetrievalOutcome.EXCLUDED_BY_POLICY);
      store(snapshot);
      return "EXCLUDED_BY_POLICY: " + decision.reason()
        + ". Do not quote this source. If no other source covers the dimension, report it as "
        + "unknown because the source could not be accessed.";
    }

    if (decision.verdict() == AccessPolicyCheck.Decision.Verdict.DEFER) {
      return "RATE_LIMITED: " + decision.reason() + ". Fetch a different host first, then retry.";
    }

    var host = AccessPolicyCheck.hostOf(url);
    lastFetchPerHost.put(host, Instant.now());

    try {
      var request = HttpRequest
        .newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(20))
        .header("User-Agent", "framework-research/1.0")
        .GET()
        .build();
      var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

      if (response.statusCode() >= 400) {
        var snapshot = failedSnapshot(url, RetrievalOutcome.UNREACHABLE);
        store(snapshot);
        return "UNREACHABLE: HTTP " + response.statusCode()
          + ". Report this dimension as unknown because the source could not be read, which is "
          + "different from the source not addressing it.";
      }

      var text = stripMarkup(response.body());
      var snapshot = new SourceSnapshot(
        snapshotId(url),
        url,
        Instant.now(),
        null,
        Integer.toHexString(text.hashCode()),
        text,
        RetrievalOutcome.RETRIEVED
      );
      store(snapshot);

      var excerpt = text.length() > MODEL_EXCERPT_LIMIT
        ? text.substring(0, MODEL_EXCERPT_LIMIT)
        : text;
      return "snapshotId=" + snapshot.snapshotId() + "\n\n" + excerpt;
    } catch (Exception e) {
      logger.warn("could not retrieve {}", url, e);
      store(failedSnapshot(url, RetrievalOutcome.UNREACHABLE));
      return "UNREACHABLE: " + e.getClass().getSimpleName()
        + ". Report this dimension as unknown because the source could not be read.";
    }
  }

  private void store(SourceSnapshot snapshot) {
    componentClient
      .forKeyValueEntity(snapshot.snapshotId())
      .method(SourceSnapshotEntity::store)
      .invoke(snapshot);
  }

  private SourceSnapshot failedSnapshot(String url, RetrievalOutcome outcome) {
    return new SourceSnapshot(snapshotId(url), url, Instant.now(), null, "", "", outcome);
  }

  /**
   * Snapshot ids are per-url-per-day. Stable enough that one task's repeated reads share a
   * snapshot, and distinct enough that tomorrow's fetch does not silently overwrite the text an
   * existing quote was checked against.
   */
  static String snapshotId(String url) {
    var day = Instant.now().toString().substring(0, 10);
    return "snap-" + Integer.toHexString(url.hashCode()) + "-" + day;
  }

  /** Reduces an HTML page to readable text. Quotes are checked against this, not against markup. */
  static String stripMarkup(String body) {
    if (body == null) return "";
    return body
      .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
      .replaceAll("(?s)<!--.*?-->", " ")
      .replaceAll("(?s)<[^>]+>", " ")
      .replace("&nbsp;", " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replaceAll("\\s+", " ")
      .trim();
  }
}

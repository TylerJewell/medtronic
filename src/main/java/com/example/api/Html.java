package com.example.api;

import akka.http.javadsl.model.ContentTypes;
import akka.http.javadsl.model.HttpResponse;
import akka.http.javadsl.model.StatusCode;
import akka.http.javadsl.model.StatusCodes;
import akka.javasdk.http.HttpResponses;
import java.nio.charset.StandardCharsets;

/**
 * Builds pages, and escapes everything that goes into them.
 *
 * <p>This console renders text fetched from arbitrary websites — evidence quotes, framework names,
 * source titles — into pages an engineer reads. Attacker-influenced content in the corpus is the
 * normal operating condition here, not an attack scenario, so escaping is not a precaution applied
 * where it seems warranted.
 *
 * <p>There is deliberately no method that emits an unescaped value. Markup is assembled from
 * literals in this class and from {@link #esc} output, so a page cannot be written that forgets.
 */
public final class Html {

  private Html() {}

  /** Escapes text for use in element content or a quoted attribute value. */
  public static String esc(String raw) {
    if (raw == null) return "";
    var out = new StringBuilder(raw.length() + 16);
    for (var i = 0; i < raw.length(); i++) {
      var c = raw.charAt(i);
      switch (c) {
        case '&' -> out.append("&amp;");
        case '<' -> out.append("&lt;");
        case '>' -> out.append("&gt;");
        case '"' -> out.append("&quot;");
        case '\'' -> out.append("&#x27;");
        default -> out.append(c);
      }
    }
    return out.toString();
  }

  /** Escapes a value for use inside a URL path segment or query value. */
  public static String url(String raw) {
    if (raw == null) return "";
    return java.net.URLEncoder.encode(raw, StandardCharsets.UTF_8);
  }

  public static String link(String href, String text) {
    return "<a href=\"" + esc(href) + "\">" + esc(text) + "</a>";
  }

  /**
   * Wraps body markup in the page shell.
   *
   * @param refreshSeconds when positive, adds a meta refresh — the JavaScript-free way to watch
   *     work in progress
   */
  public static String page(String title, String body, String footerNote, int refreshSeconds) {
    var refresh = refreshSeconds > 0
      ? "<meta http-equiv=\"refresh\" content=\"" + refreshSeconds + "\">"
      : "";
    return """
      <!DOCTYPE html>
      <html lang="en">
      <head>
      <meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <title>%s — Framework Research</title>
      <link rel="stylesheet" href="/assets/console.css">
      %s
      </head>
      <body>
      <header>
      <h1>%s</h1>
      <nav>
      <a href="/">Watchlist</a>
      <a href="/compare">Comparison</a>
      <a href="/candidates">Candidates</a>
      <a href="/activity">Activity</a>
      <a href="/rubric">Rubric</a>
      </nav>
      </header>
      <main>
      %s
      </main>
      <footer>%s</footer>
      </body>
      </html>
      """.formatted(esc(title), refresh, esc(title), body, esc(footerNote));
  }

  public static String page(String title, String body, String footerNote) {
    return page(title, body, footerNote, 0);
  }

  public static HttpResponse ok(String html) {
    return respond(StatusCodes.OK, html);
  }

  public static HttpResponse respond(StatusCode status, String html) {
    return HttpResponses.of(
      status,
      ContentTypes.TEXT_HTML_UTF8,
      html.getBytes(StandardCharsets.UTF_8)
    );
  }

  /** A redirect after a form post, so a reload never resubmits. */
  public static HttpResponse seeOther(String location) {
    return HttpResponse
      .create()
      .withStatus(StatusCodes.SEE_OTHER)
      .addHeader(akka.http.javadsl.model.headers.Location.create(location));
  }

  public static HttpResponse notFound(String what) {
    return respond(
      StatusCodes.NOT_FOUND,
      page("Not found", "<p>" + esc(what) + "</p>", "")
    );
  }

  public static HttpResponse badRequest(String message) {
    return respond(
      StatusCodes.BAD_REQUEST,
      page("Cannot do that", "<p class=\"error\">" + esc(message) + "</p>", "")
    );
  }
}

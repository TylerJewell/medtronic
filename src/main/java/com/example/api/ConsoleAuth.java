package com.example.api;

import akka.http.javadsl.model.HttpResponse;
import akka.http.javadsl.model.StatusCodes;
import akka.http.javadsl.model.HttpHeader;
import akka.javasdk.http.RequestContext;
import com.typesafe.config.Config;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;

/**
 * Gates the console behind HTTP Basic credentials.
 *
 * <p>The console mutates state and spends money: starting discovery runs a model, and declining a
 * candidate is remembered so discovery will not raise it again. Left open, an anonymous caller
 * could quietly narrow the watchlist, which is the exact failure the system exists to prevent.
 *
 * <p>Basic rather than a bearer token because the console has no client-side scripting. A browser
 * can be asked for Basic credentials and will then send them on ordinary navigation; a bearer token
 * would need JavaScript to attach.
 *
 * <p>Fails closed. With no password configured every request is refused, so a deployment that
 * forgets to set one is unreachable rather than unprotected.
 */
public class ConsoleAuth {

  private static final String REALM = "Framework Research";

  private final String username;
  private final String password;

  public ConsoleAuth(Config config) {
    this.username = read(config, "research.console.username");
    this.password = read(config, "research.console.password");
  }

  /**
   * Returns the response to send instead of the page, or empty when the caller may proceed.
   */
  public Optional<HttpResponse> reject(RequestContext requestContext) {
    if (password.isEmpty()) {
      return Optional.of(
        Html.respond(
          StatusCodes.SERVICE_UNAVAILABLE,
          Html.page(
            "Console not configured",
            "<p>No console password is set, so the console refuses every request. Set "
            + "<code>RESEARCH_CONSOLE_PASSWORD</code> in the environment and restart the service.</p>",
            ""
          )
        )
      );
    }

    var supplied = requestContext
      .requestHeader("Authorization")
      .map(HttpHeader::value)
      .flatMap(ConsoleAuth::decodeBasic);

    if (supplied.isPresent() && matches(supplied.get())) {
      return Optional.empty();
    }
    return Optional.of(challenge());
  }

  private boolean matches(String credentials) {
    return constantTimeEquals(credentials, username + ":" + password);
  }

  private static HttpResponse challenge() {
    return Html
      .respond(
        StatusCodes.UNAUTHORIZED,
        Html.page("Sign in", "<p>These pages require a sign-in.</p>", "")
      )
      .addHeader(akka.http.javadsl.model.headers.RawHeader.create(
        "WWW-Authenticate", "Basic realm=\"" + REALM + "\", charset=\"UTF-8\""
      ));
  }

  private static Optional<String> decodeBasic(String header) {
    if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6)) {
      return Optional.empty();
    }
    try {
      var decoded = Base64.getDecoder().decode(header.substring(6).trim());
      return Optional.of(new String(decoded, StandardCharsets.UTF_8));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  /** Compared over fixed-length digests so a wrong password cannot be found one character at a time. */
  private static boolean constantTimeEquals(String a, String b) {
    return MessageDigest.isEqual(
      sha256(a == null ? "" : a),
      sha256(b == null ? "" : b)
    );
  }

  private static byte[] sha256(String value) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every Java platform", e);
    }
  }

  private static String read(Config config, String path) {
    return config.hasPath(path) ? config.getString(path).trim() : "";
  }
}

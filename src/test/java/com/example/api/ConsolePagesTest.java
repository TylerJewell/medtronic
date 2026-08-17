package com.example.api;

import static org.assertj.core.api.Assertions.assertThat;

import akka.http.javadsl.model.ContentTypes;
import akka.http.javadsl.model.MediaTypes;
import akka.http.javadsl.model.StatusCodes;
import akka.javasdk.testkit.TestKitSupport;
import com.example.application.FrameworkEntity;
import com.example.domain.Framework;
import com.example.domain.SourceRef;
import com.example.domain.SourceRef.SourceKind;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contract tests for the console.
 *
 * <p>Two of these — the escaping test and the no-script test — exist because this console renders
 * text fetched from arbitrary websites. They are the difference between the page being safe today
 * and staying safe as pages are added.
 */
class ConsolePagesTest extends TestKitSupport {

  private static final List<String> PAGES = List.of("/", "/compare", "/candidates", "/activity", "/rubric");

  /** The console refuses unauthenticated callers, so tests must present credentials. */
  @Override
  protected akka.javasdk.testkit.TestKit.Settings testKitSettings() {
    return super.testKitSettings().withAdditionalConfig(
      """
      research.console.username = "researcher"
      research.console.password = "test-secret"
      """
    );
  }

  private static final String CREDENTIALS = "Basic " + java.util.Base64.getEncoder()
    .encodeToString("researcher:test-secret".getBytes(StandardCharsets.UTF_8));

  private String body(String path) {
    var response = httpClient.GET(path).addHeader("Authorization", CREDENTIALS).invoke();
    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.OK);
    assertThat(response.httpResponse().entity().getContentType().mediaType())
      .isEqualTo(MediaTypes.TEXT_HTML);
    return response.body() == null ? "" : response.body().utf8String();
  }

  @Test
  void everyPageRendersAsHtml() {
    for (var page : PAGES) {
      assertThat(body(page)).contains("<!DOCTYPE html>");
    }
  }

  @Test
  void theStylesheetIsServedFromStaticResources() {
    var response = httpClient.GET("/assets/console.css").addHeader("Authorization", CREDENTIALS).invoke();
    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.OK);
  }

  @Test
  void noPageContainsAnyScript() {
    // The console is JavaScript-free by contract, not by intention. This is what keeps it so.
    for (var page : PAGES) {
      assertThat(body(page)).doesNotContain("<script");
    }
  }

  @Test
  void theRubricPageListsTheCriteriaEveryFrameworkIsJudgedOn() {
    var html = body("/rubric");
    assertThat(html).contains("Durable execution");
    assertThat(html).contains("Multi-agent coordination");
  }

  @Test
  void anEmptyWatchlistSaysSoRatherThanRenderingAnEmptyTable() {
    assertThat(body("/")).contains("No frameworks are tracked yet");
  }

  @Test
  void anUnknownFrameworkIsNotFound() {
    var response = httpClient.GET("/framework/does-not-exist").addHeader("Authorization", CREDENTIALS).invoke();
    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.NOT_FOUND);
  }

  @Test
  void anUnknownDimensionIsNotFound() {
    propose("known-fw", "Known", "Somebody");
    var response = httpClient.GET("/cell/known-fw/no-such-dimension").addHeader("Authorization", CREDENTIALS).invoke();
    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.NOT_FOUND);
  }

  @Test
  void decliningACandidateWithoutAReasonIsRefusedAndChangesNothing() {
    propose("declinable", "Declinable", "Somebody");

    var response = httpClient
      .POST("/candidates/declinable/reject")
      .addHeader("Authorization", CREDENTIALS)
      .withRequestBody(FORM, "".getBytes(StandardCharsets.UTF_8))
      .invoke();

    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.BAD_REQUEST);
    assertThat(state("declinable").state()).isEqualTo(Framework.State.PROPOSED);
  }

  @Test
  void decliningWithAReasonRedirectsAndKeepsTheReason() {
    propose("declined", "Declined", "Somebody");

    var response = httpClient
      .POST("/candidates/declined/reject")
      .addHeader("Authorization", CREDENTIALS)
      .withRequestBody(FORM, "reason=Not+an+agent+framework".getBytes(StandardCharsets.UTF_8))
      .invoke();

    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.SEE_OTHER);
    var framework = state("declined");
    assertThat(framework.state()).isEqualTo(Framework.State.REJECTED);
    assertThat(framework.stateReason()).contains("Not an agent framework");
  }

  @Test
  void acceptingAFrameworkWithNothingToReadIsRefused() {
    propose("sourceless", "Sourceless", "Somebody");

    var response = httpClient
      .POST("/candidates/sourceless/accept")
      .addHeader("Authorization", CREDENTIALS)
      .withRequestBody(FORM, "".getBytes(StandardCharsets.UTF_8))
      .invoke();

    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.BAD_REQUEST);
    assertThat(state("sourceless").state()).isEqualTo(Framework.State.PROPOSED);
  }

  @Test
  void anUnauthenticatedReaderIsChallengedRatherThanServed() {
    var response = httpClient.GET("/compare").invoke();

    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.UNAUTHORIZED);
    assertThat(response.httpResponse().getHeader("WWW-Authenticate")).isPresent();
    assertThat(response.httpResponse().getHeader("WWW-Authenticate").get().value())
      .contains("Basic realm=");
  }

  @Test
  void anUnauthenticatedCallerCannotStartWorkOrDeclineACandidate() {
    // These were the routes that cost money and quietly narrowed the watchlist when left open.
    propose("protected-fw", "Protected", "Somebody");

    var discovery = httpClient
      .POST("/discovery/run")
      .withRequestBody(FORM, "topic=anything".getBytes(StandardCharsets.UTF_8))
      .invoke();
    var rejection = httpClient
      .POST("/candidates/protected-fw/reject")
      .withRequestBody(FORM, "reason=drive+by".getBytes(StandardCharsets.UTF_8))
      .invoke();

    assertThat(discovery.httpResponse().status()).isEqualTo(StatusCodes.UNAUTHORIZED);
    assertThat(rejection.httpResponse().status()).isEqualTo(StatusCodes.UNAUTHORIZED);
    assertThat(state("protected-fw").state()).isEqualTo(Framework.State.PROPOSED);
  }

  @Test
  void thePasswordIsNotRevealedByTheChallenge() {
    var body = httpClient.GET("/").invoke();
    assertThat(body.body().utf8String()).doesNotContain("test-secret");
  }

  @Test
  void wrongCredentialsAreRefused() {
    var wrong = "Basic " + java.util.Base64.getEncoder()
      .encodeToString("researcher:not-the-password".getBytes(StandardCharsets.UTF_8));
    var response = httpClient.GET("/").addHeader("Authorization", wrong).invoke();

    assertThat(response.httpResponse().status()).isEqualTo(StatusCodes.UNAUTHORIZED);
  }

  @Test
  void untrustedTextFromTheCorpusIsEscapedWhereverItIsRendered() {
    // Framework names come from the open web. Rendering one unescaped would be stored XSS.
    var hostile = "<script>alert('xss')</script>";
    propose("hostile", hostile, "<img src=x onerror=alert(1)>");
    withSource("hostile");

    var page = httpClient.GET("/framework/hostile").addHeader("Authorization", CREDENTIALS).invoke();
    var html = page.body().utf8String();

    assertThat(html).doesNotContain("<script>alert");
    assertThat(html).doesNotContain("<img src=x");
    assertThat(html).contains("&lt;script&gt;");

    assertThat(body("/candidates")).doesNotContain("<script>alert");
  }

  private void propose(String id, String displayName, String publisher) {
    componentClient
      .forEventSourcedEntity(id)
      .method(FrameworkEntity::propose)
      .invoke(
        new FrameworkEntity.ProposeCommand(
          displayName, publisher, "Proposed by a test", "snap-test", "agentic frameworks", false
        )
      );
  }

  private void withSource(String id) {
    componentClient
      .forEventSourcedEntity(id)
      .method(FrameworkEntity::addSource)
      .invoke(SourceRef.of("https://example.com/docs", SourceKind.DOCUMENTATION));
  }

  private Framework state(String id) {
    return componentClient.forEventSourcedEntity(id).method(FrameworkEntity::get).invoke();
  }

  /** What a form submits when there is no JavaScript to build anything else. */
  private static final akka.http.javadsl.model.ContentType FORM =
    ContentTypes.APPLICATION_X_WWW_FORM_URLENCODED;
}

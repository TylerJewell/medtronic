package com.example.api;

import static org.assertj.core.api.Assertions.assertThat;
import org.awaitility.Awaitility;

import akka.javasdk.testkit.TestKitSupport;
import com.example.application.AssessmentEntity;
import com.example.application.AssessmentTools;
import com.example.application.FrameworkEntity;
import com.example.application.SourceSnapshotEntity;
import com.example.domain.AssessmentOutcome;
import com.example.domain.Evidence;
import com.example.domain.EvidenceGrounding;
import com.example.domain.Grade;
import com.example.domain.SourceRef;
import com.example.domain.SourceRef.SourceKind;
import com.example.domain.SourceSnapshot;
import com.example.domain.SourceSnapshot.RetrievalOutcome;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The MVP's actual deliverable: a matrix with real ratings in it, and the evidence behind them.
 *
 * <p>Everything here is seeded directly. No model runs and nothing is fetched, which is the point —
 * drawing a comparison must be a projection over stored data, or the same question asked twice
 * could produce two different answers.
 */
class ComparisonRenderingTest extends TestKitSupport {

  private static final String SNAPSHOT_ID = "snap-render-test";
  private static final String SOURCE_TEXT =
    "Agent and task state is persisted along the way, so work survives crashes and restarts.";
  private static final String QUOTE = "work survives crashes and restarts";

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

  private String get(String path) {
    return httpClient.GET(path).addHeader("Authorization", CREDENTIALS).invoke().body().utf8String();
  }

  private void seedGradedFramework() {
    componentClient
      .forKeyValueEntity(SNAPSHOT_ID)
      .method(SourceSnapshotEntity::store)
      .invoke(
        SourceSnapshot.retrieved(
          SNAPSHOT_ID,
          "https://independent-review.example/agents",
          Instant.now(),
          null,
          "hash",
          SOURCE_TEXT
        )
      );

    componentClient
      .forEventSourcedEntity("rendered-fw")
      .method(FrameworkEntity::propose)
      .invoke(
        new FrameworkEntity.ProposeCommand(
          "Rendered Framework", "SomeVendor", "Seeded for rendering", SNAPSHOT_ID, "test", false
        )
      );
    componentClient
      .forEventSourcedEntity("rendered-fw")
      .method(FrameworkEntity::addSource)
      .invoke(SourceRef.of("https://independent-review.example/agents", SourceKind.DOCUMENTATION));
    componentClient.forEventSourcedEntity("rendered-fw").method(FrameworkEntity::accept).invoke();

    componentClient
      .forEventSourcedEntity(AssessmentTools.assessmentId("rendered-fw", "durable-execution"))
      .method(AssessmentEntity::record)
      .invoke(
        new AssessmentEntity.RecordCommand(
          "rendered-fw",
          "durable-execution",
          1,
          new AssessmentOutcome.Graded(
            Grade.FIRST_CLASS,
            List.of(Evidence.fromPublicSource(SNAPSHOT_ID, QUOTE, false))
          ),
          List.of(EvidenceGrounding.window(SNAPSHOT_ID, SOURCE_TEXT, QUOTE).orElseThrow()),
          null,
          false
        )
      );
  }

  @Test
  void theMatrixShowsGradedCellsAndNamesEveryGapAsUnknown() {
    // Reading /rubric first seeds the rubric, so the matrix has columns to draw.
    get("/rubric");
    seedGradedFramework();

    Awaitility.await()
      .atMost(Duration.ofSeconds(20))
      .untilAsserted(() -> assertThat(get("/compare")).contains("First class"));

    var html = get("/compare");

    assertThat(html).contains("Rendered Framework");
    assertThat(html).contains("First class");

    // Nine dimensions were never assessed. Each must say so rather than render blank, and the
    // page must state how many it excluded — a matrix that hides its gaps reads as complete.
    assertThat(html).contains("Unknown — no source found");
    assertThat(html).contains("9 of 10 cells are unknown");
    assertThat(html).contains("cells are unknown and are excluded from any summary");

    assertThat(html).contains("/cell/rendered-fw/durable-execution");
  }

  @Test
  void everyGradedCellLeadsToTheQuotedPassageBehindIt() {
    get("/rubric");
    seedGradedFramework();

    Awaitility.await()
      .atMost(Duration.ofSeconds(20))
      .untilAsserted(() -> assertThat(get("/compare")).contains("First class"));

    var cell = get("/cell/rendered-fw/durable-execution");

    assertThat(cell).contains(QUOTE);
    assertThat(cell).contains("https://independent-review.example/agents");
    assertThat(cell).contains("retrieved ");
    assertThat(cell).contains("First class");
  }

  @Test
  void anUnassessedCellSaysSoRatherThanShowingNothing() {
    get("/rubric");
    seedGradedFramework();

    var cell = get("/cell/rendered-fw/licensing");

    assertThat(cell).contains("Unknown — no source found");
    assertThat(cell).contains("has not been assessed");
  }

  @Test
  void theCoverageLineReportsWhatDiscoveryHasAndHasNotSeen() {
    get("/rubric");
    seedGradedFramework();

    var html = get("/compare");

    assertThat(html).contains("candidates considered");
    assertThat(html).contains("rejected");
    assertThat(html).contains("discovery last ran");
  }
}

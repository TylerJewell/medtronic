package com.example.api;

import akka.http.javadsl.model.HttpEntity;
import akka.http.javadsl.model.HttpResponse;
import akka.javasdk.annotations.Acl;
import akka.javasdk.annotations.http.Get;
import akka.javasdk.annotations.http.HttpEndpoint;
import akka.javasdk.annotations.http.Post;
import akka.javasdk.client.ComponentClient;
import akka.javasdk.http.AbstractHttpEndpoint;
import com.example.api.pages.ActivityPage;
import com.example.api.pages.CandidatesPage;
import com.example.api.pages.CellPage;
import com.example.api.pages.ComparisonPage;
import com.example.api.pages.FrameworkPage;
import com.example.api.pages.RubricPage;
import com.example.api.pages.WatchlistPage;
import com.example.application.AssessmentMatrixView;
import com.example.application.AssessmentMatrixView.AssessmentRow;
import com.example.application.AssessmentTools;
import com.example.application.CandidateScout;
import com.example.application.FrameworkDirectoryView;
import com.example.application.FrameworkDirectoryView.FrameworkRow;
import com.example.application.FrameworkEntity;
import com.example.application.FrameworkResearcher;
import com.example.application.ResearchActivityEntity;
import com.example.application.ResearchTasks;
import com.example.application.RubricEntity;
import com.example.application.RubricSeed;
import com.example.application.SourceSnapshotEntity;
import com.example.domain.Assessment;
import com.example.domain.Framework;
import com.example.domain.ResearchActivity;
import com.example.domain.Rubric;
import com.example.domain.SourceSnapshot;
import com.typesafe.config.Config;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The console: plain HTML pages, form posts, and hyperlinks. No client-side scripting anywhere.
 *
 * <p>Pages are generated per request rather than served from {@code static-resources}, because
 * files on the classpath are fixed when the service is built and a comparison drawn from live
 * assessments is not. Only the stylesheet is genuinely static.
 *
 * <p>Rendering never triggers retrieval and never calls a model. A comparison has to mean the same
 * thing each time it is drawn.
 */
@HttpEndpoint
@Acl(allow = @Acl.Matcher(principal = Acl.Principal.INTERNET))
public class ResearchConsoleEndpoint extends AbstractHttpEndpoint {

  private final ComponentClient componentClient;
  private final ConsoleAuth auth;

  public ResearchConsoleEndpoint(ComponentClient componentClient, Config config) {
    this.componentClient = componentClient;
    this.auth = new ConsoleAuth(config);
  }

  // ---------------------------------------------------------------- pages

  @Get("/")
  public HttpResponse watchlist() {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var rubric = rubric();
    var all = allFrameworks();
    var tracked = withState(all, Framework.State.TRACKED);
    var pending = withState(all, Framework.State.PROPOSED).size();

    var assessments = allAssessments()
      .stream()
      .collect(Collectors.groupingBy(AssessmentRow::frameworkId));

    return Html.ok(
      WatchlistPage.render(tracked, pending, assessments, rubric, Instant.now())
    );
  }

  @Get("/compare")
  public HttpResponse compare() {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var rubric = rubric();
    var all = allFrameworks();
    var requested = requestContext().queryParams().getString("frameworks").orElse(null);

    var tracked = withState(all, Framework.State.TRACKED);
    if (requested != null) {
      var wanted = List.of(requested.split(","));
      tracked = tracked.stream().filter(f -> wanted.contains(f.frameworkId())).toList();
    }

    var byCell = allAssessments()
      .stream()
      .collect(Collectors.toMap(
        r -> ComparisonPage.key(r.frameworkId(), r.dimensionId()),
        r -> r,
        (a, b) -> b
      ));

    var coverage = new ComparisonPage.Coverage(
      all.size(),
      withState(all, Framework.State.REJECTED).size(),
      withState(all, Framework.State.PROPOSED).size(),
      lastDiscoveryRun(all)
    );

    return Html.ok(ComparisonPage.render(tracked, rubric, byCell, coverage));
  }

  @Get("/cell/{frameworkId}/{dimensionId}")
  public HttpResponse cell(String frameworkId, String dimensionId) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var framework = framework(frameworkId);
    if (!framework.exists()) return Html.notFound("No such framework: " + frameworkId);

    var dimension = rubric().find(dimensionId);
    if (dimension.isEmpty()) return Html.notFound("No such dimension: " + dimensionId);

    var assessment = componentClient
      .forEventSourcedEntity(AssessmentTools.assessmentId(frameworkId, dimensionId))
      .method(com.example.application.AssessmentEntity::get)
      .invoke();

    return Html.ok(
      CellPage.render(framework, dimension.get(), assessment, snapshotsFor(assessment), Instant.now())
    );
  }

  @Get("/framework/{frameworkId}")
  public HttpResponse frameworkDetail(String frameworkId) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    return frameworkPage(frameworkId);
  }

  @Get("/rubric")
  public HttpResponse rubricPage() {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    return Html.ok(RubricPage.render(rubric()));
  }

  @Get("/candidates")
  public HttpResponse candidates() {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var all = allFrameworks();
    return Html.ok(
      CandidatesPage.render(
        withState(all, Framework.State.PROPOSED),
        withState(all, Framework.State.REJECTED),
        Instant.now()
      )
    );
  }

  @Get("/activity")
  public HttpResponse activity() {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var tracked = componentClient
      .forKeyValueEntity(ResearchActivityEntity.ID)
      .method(ResearchActivityEntity::get)
      .invoke();

    var running = tracked.recent().stream().map(this::describe).toList();
    return Html.ok(ActivityPage.render(running));
  }

  // ------------------------------------------------------------ mutations

  @Post("/candidates/{frameworkId}/accept")
  public HttpResponse accept(String frameworkId, HttpEntity.Strict body) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var framework = framework(frameworkId);
    if (!framework.exists()) return Html.notFound("No such framework: " + frameworkId);

    try {
      componentClient
        .forEventSourcedEntity(frameworkId)
        .method(FrameworkEntity::accept)
        .invoke();
    } catch (RuntimeException e) {
      return Html.badRequest(e.getMessage());
    }
    startResearch(frameworkId);
    return Html.seeOther("/framework/" + frameworkId);
  }

  @Post("/candidates/{frameworkId}/reject")
  public HttpResponse reject(String frameworkId, HttpEntity.Strict body) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var reason = FormData.parse(body).get("reason");
    if (reason == null) {
      // Refused rather than defaulted: the reason is what stops the candidate being re-proposed,
      // so an anonymous rejection would quietly reopen the gap it was meant to close.
      return Html.badRequest("Say why you are declining this candidate — the reason is kept so it "
        + "is not proposed to you again.");
    }
    try {
      componentClient
        .forEventSourcedEntity(frameworkId)
        .method(FrameworkEntity::reject)
        .invoke(reason);
    } catch (RuntimeException e) {
      return Html.badRequest(e.getMessage());
    }
    return Html.seeOther("/candidates");
  }

  @Post("/framework/{frameworkId}/research")
  public HttpResponse research(String frameworkId, HttpEntity.Strict body) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var framework = framework(frameworkId);
    if (!framework.exists()) return Html.notFound("No such framework: " + frameworkId);
    startResearch(frameworkId);
    return Html.seeOther("/activity");
  }

  @Post("/discovery/run")
  public HttpResponse runDiscovery(HttpEntity.Strict body) {
    var denied = auth.reject(requestContext());
    if (denied.isPresent()) return denied.get();

    var topic = FormData.parse(body).get("topic");
    if (topic == null) return Html.badRequest("Name the problem space to search.");

    var taskId = componentClient
      .forAutonomousAgent(CandidateScout.class, UUID.randomUUID().toString())
      .runSingleTask(
        ResearchTasks.DISCOVER_CANDIDATES.instructions(
          "Find frameworks in this problem space that are missing from the watchlist: " + topic
        )
      );
    track(taskId, ResearchActivity.Kind.DISCOVER_CANDIDATES, topic);
    return Html.seeOther("/activity");
  }

  // -------------------------------------------------------------- helpers

  private HttpResponse frameworkPage(String frameworkId) {
    var framework = framework(frameworkId);
    if (!framework.exists()) return Html.notFound("No such framework: " + frameworkId);

    var byDimension = componentClient
      .forView()
      .method(AssessmentMatrixView::byFramework)
      .invoke(frameworkId)
      .assessments()
      .stream()
      .collect(Collectors.toMap(AssessmentRow::dimensionId, r -> r, (a, b) -> b));

    return Html.ok(FrameworkPage.render(framework, rubric(), byDimension));
  }

  private void startResearch(String frameworkId) {
    var dimensions = rubric()
      .active()
      .stream()
      .map(d -> "- " + d.dimensionId() + ": " + d.definition())
      .collect(Collectors.joining("\n"));

    componentClient
      .forAutonomousAgent(FrameworkResearcher.class, UUID.randomUUID().toString())
      .runSingleTask(
        ResearchTasks.RESEARCH_FRAMEWORK.instructions(
          "Assess framework '" + frameworkId + "' on every dimension below.\n\n" + dimensions
        )
      );
  }

  /** Remembers a started run so the activity page can report it. */
  private void track(String taskId, ResearchActivity.Kind kind, String subject) {
    componentClient
      .forKeyValueEntity(ResearchActivityEntity.ID)
      .method(ResearchActivityEntity::started)
      .invoke(new ResearchActivity.TrackedTask(taskId, kind, subject, Instant.now()));
  }

  /**
   * Reads a tracked run's current status from the runtime.
   *
   * <p>Status is asked for rather than stored, so the page cannot show a run as in progress after
   * it has finished. A task the runtime no longer knows about is reported as unknown rather than
   * omitted — silently dropping it would make the page look emptier than the truth.
   */
  private ActivityPage.Running describe(ResearchActivity.TrackedTask task) {
    String status;
    try {
      var snapshot = switch (task.kind()) {
        case RESEARCH_FRAMEWORK -> componentClient
          .forTask(task.taskId())
          .get(ResearchTasks.RESEARCH_FRAMEWORK);
        case DISCOVER_CANDIDATES -> componentClient
          .forTask(task.taskId())
          .get(ResearchTasks.DISCOVER_CANDIDATES);
      };
      status = snapshot.status().name().toLowerCase().replace('_', ' ');
    } catch (RuntimeException e) {
      status = "unknown";
    }
    var subject = task.kind() == ResearchActivity.Kind.DISCOVER_CANDIDATES
      ? "discovery: " + task.subject()
      : task.subject();
    return new ActivityPage.Running(
      task.taskId(),
      subject,
      task.kind() == ResearchActivity.Kind.RESEARCH_FRAMEWORK ? null : "—",
      status,
      task.startedAt().toString()
    );
  }

  private Framework framework(String frameworkId) {
    return componentClient
      .forEventSourcedEntity(frameworkId)
      .method(FrameworkEntity::get)
      .invoke();
  }

  /**
   * Reads the rubric, seeding version 1 on first use. Seeding here rather than at startup keeps the
   * dimensions in one place and makes the console usable on a fresh deployment without a
   * provisioning step.
   */
  private Rubric rubric() {
    var current = componentClient
      .forEventSourcedEntity(RubricEntity.ID)
      .method(RubricEntity::get)
      .invoke();
    if (!current.dimensions().isEmpty()) return current;

    for (var dimension : RubricSeed.version1()) {
      componentClient
        .forEventSourcedEntity(RubricEntity.ID)
        .method(RubricEntity::addDimension)
        .invoke(dimension);
    }
    return componentClient
      .forEventSourcedEntity(RubricEntity.ID)
      .method(RubricEntity::get)
      .invoke();
  }

  private List<FrameworkRow> allFrameworks() {
    return componentClient.forView().method(FrameworkDirectoryView::all).invoke().frameworks();
  }

  private List<AssessmentRow> allAssessments() {
    return componentClient.forView().method(AssessmentMatrixView::all).invoke().assessments();
  }

  private static List<FrameworkRow> withState(List<FrameworkRow> rows, Framework.State state) {
    return rows.stream().filter(r -> state.name().equals(r.state())).toList();
  }

  private static String lastDiscoveryRun(List<FrameworkRow> rows) {
    return rows
      .stream()
      .map(FrameworkRow::proposedAt)
      .filter(at -> at != null && !at.isEmpty())
      .max(String::compareTo)
      .orElse("");
  }

  private Map<String, SourceSnapshot> snapshotsFor(Assessment assessment) {
    var snapshots = new HashMap<String, SourceSnapshot>();
    if (!assessment.exists()) return snapshots;
    for (var evidence : assessment.effectiveOutcome().evidence()) {
      if (snapshots.containsKey(evidence.snapshotId())) continue;
      var snapshot = componentClient
        .forKeyValueEntity(evidence.snapshotId())
        .method(SourceSnapshotEntity::get)
        .invoke();
      if (snapshot != null) snapshots.put(evidence.snapshotId(), snapshot);
    }
    return snapshots;
  }
}

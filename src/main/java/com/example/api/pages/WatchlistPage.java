package com.example.api.pages;

import com.example.api.Html;
import com.example.application.AssessmentMatrixView.AssessmentRow;
import com.example.application.FrameworkDirectoryView.FrameworkRow;
import com.example.domain.Rubric;
import com.example.domain.Staleness;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Tracked frameworks and how much is actually known about each. */
public final class WatchlistPage {

  private WatchlistPage() {}

  public static String render(
    List<FrameworkRow> tracked,
    int pendingProposals,
    Map<String, List<AssessmentRow>> assessmentsByFramework,
    Rubric rubric,
    Instant now
  ) {
    var body = new StringBuilder();

    if (pendingProposals > 0) {
      body
        .append("<div class=\"disclosure\">")
        .append(pendingProposals)
        .append(pendingProposals == 1 ? " candidate is" : " candidates are")
        .append(" waiting on a decision. ")
        .append(Html.link("/candidates", "Review them"))
        .append("</div>");
    }

    if (tracked.isEmpty()) {
      body.append(
        "<p>No frameworks are tracked yet. Accept a candidate, or run discovery from the "
        + Html.link("/candidates", "candidates page") + ".</p>"
      );
      return Html.page("Watchlist", body.toString(), footer(rubric));
    }

    var dimensionCount = rubric.active().size();
    body.append("<div class=\"scroll\"><table>");
    body.append(
      "<tr><th>Framework</th><th>Publisher</th><th>Graded</th><th>Unknown</th>"
      + "<th>Stale</th><th>Sources</th></tr>"
    );

    for (var framework : tracked) {
      var rows = assessmentsByFramework.getOrDefault(framework.frameworkId(), List.of());
      var graded = rows.stream().filter(AssessmentRow::graded).count();
      var stale = rows
        .stream()
        .filter(r -> r.assessedAt() != null && Staleness.isStale(Instant.parse(r.assessedAt()), now))
        .count();
      var unknown = dimensionCount - graded;

      body
        .append("<tr><td>")
        .append(Html.link("/framework/" + Html.url(framework.frameworkId()), framework.displayName()))
        .append(framework.relatedToThisSystem()
          ? " <span class=\"tag vendor\">related to this system</span>"
          : "")
        .append("</td><td>")
        .append(Html.esc(framework.publisher()))
        .append("</td><td>")
        .append(graded)
        .append(" / ")
        .append(dimensionCount)
        .append("</td><td>")
        .append(Math.max(unknown, 0))
        .append("</td><td>")
        .append(stale == 0 ? "—" : stale + " <span class=\"tag stale\">stale</span>")
        .append("</td><td>")
        .append(framework.sourceCount())
        .append("</td></tr>");
    }
    body.append("</table></div>");

    body
      .append("<p>")
      .append(Html.link("/compare", "Compare all tracked frameworks"))
      .append("</p>");

    return Html.page("Watchlist", body.toString(), footer(rubric));
  }

  private static String footer(Rubric rubric) {
    return "Rubric version " + rubric.version() + " · " + rubric.active().size() + " active dimensions";
  }
}

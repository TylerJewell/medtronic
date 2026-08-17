package com.example.api.pages;

import com.example.api.Html;
import com.example.application.AssessmentMatrixView.AssessmentRow;
import com.example.application.FrameworkDirectoryView.FrameworkRow;
import com.example.domain.Rubric;
import java.util.List;
import java.util.Map;

/**
 * The matrix — the artifact that replaces the hand-built table.
 *
 * <p>Rendering reads stored assessments and nothing else: no retrieval, no model call, no
 * re-derivation. A comparison has to mean the same thing every time it is drawn, and the only way
 * to guarantee that is for drawing it to be a projection.
 */
public final class ComparisonPage {

  private ComparisonPage() {}

  public static String render(
    List<FrameworkRow> frameworks,
    Rubric rubric,
    Map<String, AssessmentRow> byFrameworkAndDimension,
    Coverage coverage
  ) {
    var dimensions = rubric.active();
    var body = new StringBuilder();

    if (frameworks.isEmpty()) {
      body.append("<p>Nothing to compare yet — no frameworks are tracked.</p>");
      return Html.page("Comparison", body.toString(), footer(rubric));
    }

    var unknownCells = 0;

    body.append("<div class=\"scroll\"><table>");
    body.append("<tr><th>Framework</th>");
    for (var dimension : dimensions) {
      body.append("<th>").append(Html.esc(dimension.name())).append("</th>");
    }
    body.append("</tr>");

    for (var framework : frameworks) {
      body
        .append("<tr><td>")
        .append(Html.link("/framework/" + Html.url(framework.frameworkId()), framework.displayName()))
        .append("</td>");

      for (var dimension : dimensions) {
        var row = byFrameworkAndDimension.get(key(framework.frameworkId(), dimension.dimensionId()));
        var href = "/cell/" + Html.url(framework.frameworkId()) + "/" + Html.url(dimension.dimensionId());

        if (row == null) {
          unknownCells++;
          body.append("<td class=\"unknown\">Unknown — no source found</td>");
        } else if (row.graded()) {
          body
            .append("<td class=\"grade-")
            .append(Html.esc(row.grade().toLowerCase().replace('_', '-')))
            .append("\">")
            .append(Html.link(href, row.display()))
            .append(row.overridden() ? " <span class=\"tag\">overridden</span>" : "")
            .append("</td>");
        } else if ("Conflicting sources".equals(row.display())) {
          body.append("<td class=\"conflict\">").append(Html.link(href, row.display())).append("</td>");
        } else {
          unknownCells++;
          body.append("<td class=\"unknown\">").append(Html.link(href, row.display())).append("</td>");
        }
      }
      body.append("</tr>");
    }
    body.append("</table></div>");

    // Coverage is stated on the page rather than left for the reader to assume. A matrix that does
    // not say what it left out reads as complete whether or not it is.
    body
      .append("<div class=\"coverage\">")
      .append(coverage.candidatesConsidered())
      .append(" candidates considered · ")
      .append(coverage.candidatesRejected())
      .append(" rejected · ")
      .append(coverage.pendingProposals())
      .append(" awaiting a decision · discovery last ran ")
      .append(Html.esc(
        coverage.discoveryLastRan() == null || coverage.discoveryLastRan().isEmpty()
          ? "never"
          : coverage.discoveryLastRan()
      ))
      .append("<br>")
      .append(unknownCells)
      .append(" of ")
      .append(frameworks.size() * dimensions.size())
      .append(" cells are unknown and are excluded from any summary.")
      .append("</div>");

    return Html.page("Comparison", body.toString(), footer(rubric));
  }

  public static String key(String frameworkId, String dimensionId) {
    return frameworkId + ":" + dimensionId;
  }

  private static String footer(Rubric rubric) {
    return "Rubric version " + rubric.version();
  }

  public record Coverage(
    int candidatesConsidered,
    int candidatesRejected,
    int pendingProposals,
    String discoveryLastRan
  ) {}
}

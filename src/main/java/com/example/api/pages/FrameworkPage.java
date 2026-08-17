package com.example.api.pages;

import com.example.api.Html;
import com.example.application.AssessmentMatrixView.AssessmentRow;
import com.example.domain.Framework;
import com.example.domain.Rubric;
import java.util.List;
import java.util.Map;

/** One framework: what it is, where we read about it, and everything concluded so far. */
public final class FrameworkPage {

  private FrameworkPage() {}

  public static String render(
    Framework framework,
    Rubric rubric,
    Map<String, AssessmentRow> assessmentsByDimension
  ) {
    var body = new StringBuilder();

    if (framework.relatedToThisSystem()) {
      body.append(
        "<div class=\"disclosure\"><strong>Disclosure.</strong> This framework is related to the "
        + "system producing this comparison. It is judged on the same rubric, held to the same "
        + "evidence standard, and discovered the same way as every other candidate.</div>"
      );
    }

    body
      .append("<p class=\"meta\">")
      .append(Html.esc(framework.publisher()))
      .append(" · <span class=\"tag\">")
      .append(Html.esc(framework.state().name().toLowerCase()))
      .append("</span></p>");

    if (framework.stateReason() != null) {
      body.append("<p>").append(Html.esc(framework.stateReason())).append("</p>");
    }

    if (!framework.aliases().isEmpty()) {
      body
        .append("<p class=\"meta\">Also known as ")
        .append(Html.esc(String.join(", ", framework.aliases())))
        .append("</p>");
    }

    body.append("<h2>Sources</h2>");
    if (framework.sources().isEmpty()) {
      body.append("<p>No sources recorded.</p>");
    } else {
      body.append("<ul>");
      for (var source : framework.sources()) {
        body.append("<li>").append(Html.link(source.url(), source.url()));
        body.append(" <span class=\"tag\">").append(Html.esc(source.kind().name().toLowerCase())).append("</span>");
        if (!source.retrievable()) {
          // Excluded by policy is reported, not silently skipped — it is a gap in coverage.
          body
            .append(" <span class=\"tag stale\">excluded: ")
            .append(Html.esc(source.policy().exclusionReason()))
            .append("</span>");
        }
        body.append("</li>");
      }
      body.append("</ul>");
    }

    body.append("<h2>Assessments</h2><div class=\"scroll\"><table>");
    body.append("<tr><th>Dimension</th><th>Conclusion</th><th>Evidence</th><th>Assessed</th></tr>");
    for (var dimension : rubric.active()) {
      var row = assessmentsByDimension.get(dimension.dimensionId());
      var href = "/cell/" + Html.url(framework.frameworkId()) + "/" + Html.url(dimension.dimensionId());
      body.append("<tr><td>").append(Html.esc(dimension.name())).append("</td>");
      if (row == null) {
        body.append("<td class=\"unknown\">").append(Html.link(href, "Unknown — no source found")).append("</td>");
        body.append("<td>—</td><td>—</td>");
      } else {
        body
          .append(row.graded() ? "<td>" : "<td class=\"unknown\">")
          .append(Html.link(href, row.display()))
          .append("</td><td>")
          .append(row.evidenceCount())
          .append("</td><td>")
          .append(Html.esc(row.assessedAt()))
          .append("</td>");
      }
      body.append("</tr>");
    }
    body.append("</table></div>");

    if (framework.state() == Framework.State.TRACKED) {
      body
        .append("<form method=\"post\" action=\"/framework/")
        .append(Html.esc(framework.frameworkId()))
        .append("/research\"><button type=\"submit\">Research this framework</button></form>");
    }

    return Html.page(framework.displayName(), body.toString(), "Rubric version " + rubric.version());
  }
}

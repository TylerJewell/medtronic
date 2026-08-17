package com.example.api.pages;

import com.example.api.Html;
import com.example.domain.Rubric;

/** The criteria in force, and what each one actually asks. */
public final class RubricPage {

  private RubricPage() {}

  public static String render(Rubric rubric) {
    var body = new StringBuilder();
    body
      .append("<p class=\"meta\">Version ")
      .append(rubric.version())
      .append(" · every framework is judged on exactly these criteria.</p>");

    if (rubric.dimensions().isEmpty()) {
      body.append("<p>No dimensions defined yet.</p>");
      return Html.page("Rubric", body.toString(), "");
    }

    body.append("<div class=\"scroll\"><table>");
    body.append("<tr><th>Dimension</th><th>What it asks</th><th>Status</th></tr>");
    for (var dimension : rubric.dimensions()) {
      body
        .append("<tr><td>")
        .append(Html.esc(dimension.name()))
        .append("</td><td>")
        .append(Html.esc(dimension.definition()))
        .append("</td><td>")
        .append(dimension.active() ? "active" : "retired")
        .append("</td></tr>");
    }
    body.append("</table></div>");

    body.append(
      "<p class=\"meta\">Retired dimensions are kept rather than deleted, so comparisons produced "
      + "under an earlier version stay readable.</p>"
    );

    return Html.page("Rubric", body.toString(), "");
  }
}

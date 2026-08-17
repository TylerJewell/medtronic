package com.example.api.pages;

import com.example.api.Html;
import com.example.domain.Assessment;
import com.example.domain.AssessmentOutcome;
import com.example.domain.Evidence;
import com.example.domain.Framework;
import com.example.domain.Rubric;
import com.example.domain.SourceSnapshot;
import com.example.domain.Staleness;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The evidence behind one cell.
 *
 * <p>This page is what makes the matrix worth reading. A grade a reader cannot trace to a passage
 * is an opinion, and an opinion from a system carries no more weight than one from a stranger.
 */
public final class CellPage {

  private CellPage() {}

  public static String render(
    Framework framework,
    Rubric.Dimension dimension,
    Assessment assessment,
    Map<String, SourceSnapshot> snapshots,
    Instant now
  ) {
    var body = new StringBuilder();

    body
      .append("<p class=\"meta\">")
      .append(Html.link("/framework/" + Html.url(framework.frameworkId()), framework.displayName()))
      .append(" · ")
      .append(Html.esc(dimension.name()))
      .append("</p>");

    if (framework.relatedToThisSystem()) {
      body.append(disclosure());
    }

    body.append("<p><strong>").append(Html.esc(dimension.definition())).append("</strong></p>");

    if (!assessment.exists()) {
      body.append("<h2>Unknown — no source found</h2>");
      body.append("<p>This dimension has not been assessed for this framework.</p>");
      return Html.page("Evidence", body.toString(), "");
    }

    var outcome = assessment.effectiveOutcome();
    body.append("<h2>").append(Html.esc(outcome.display())).append("</h2>");

    if (assessment.assessedAt() != null && Staleness.isStale(assessment.assessedAt(), now)) {
      body
        .append("<p><span class=\"tag stale\">stale</span> last verified ")
        .append(Staleness.daysSince(assessment.assessedAt(), now))
        .append(" days ago</p>");
    }

    if (assessment.overridden()) {
      var override = assessment.override();
      body
        .append("<div class=\"disclosure\"><strong>Corrected by a researcher.</strong> ")
        .append(Html.esc(override.author()))
        .append(" recorded: ")
        .append(Html.esc(override.justification()))
        .append("<br><span class=\"meta\">The system's own conclusion was &ldquo;")
        .append(Html.esc(assessment.outcome().display()))
        .append("&rdquo; and is retained below.</span></div>");
    }

    if (outcome instanceof AssessmentOutcome.UnknownInaccessible inaccessible) {
      // Distinguished from "no source addresses this" because it is a problem this system can fix.
      body
        .append("<p>The sources for this dimension could not be read: ")
        .append(Html.esc(inaccessible.reason()))
        .append(" Existing evidence, if any, is retained rather than downgraded.</p>");
    }

    if (outcome instanceof AssessmentOutcome.Contradicted) {
      body.append(
        "<p>Sources disagree. Both are shown; neither has been chosen on your behalf.</p>"
      );
    }

    body.append(renderEvidence(outcome.evidence(), snapshots));

    return Html.page("Evidence", body.toString(), "");
  }

  private static String renderEvidence(List<Evidence> evidence, Map<String, SourceSnapshot> snapshots) {
    if (evidence.isEmpty()) return "";
    var out = new StringBuilder("<h2>Evidence</h2>");
    for (var item : evidence) {
      var snapshot = snapshots.get(item.snapshotId());
      out
        .append("<div class=\"evidence\"><blockquote>")
        .append(Html.esc(item.quote()))
        .append("</blockquote><div class=\"meta\">");
      if (snapshot != null) {
        out
          .append(Html.link(snapshot.url(), snapshot.url()))
          .append("<br>retrieved ")
          .append(Html.esc(snapshot.retrievedAt().toString()));
        if (snapshot.publishedAt() != null) {
          out.append(" · published ").append(Html.esc(snapshot.publishedAt().toString()));
        }
      } else {
        out.append("source snapshot ").append(Html.esc(item.snapshotId()));
      }
      if (item.vendorSourced()) {
        out.append("<br><span class=\"tag vendor\">published by the framework's own vendor</span>");
      }
      out.append("</div></div>");
    }
    return out.toString();
  }

  private static String disclosure() {
    return "<div class=\"disclosure\"><strong>Disclosure.</strong> This framework is related to the "
      + "system producing this comparison. It is judged on the same rubric, held to the same "
      + "evidence standard, and discovered the same way as every other candidate.</div>";
  }
}

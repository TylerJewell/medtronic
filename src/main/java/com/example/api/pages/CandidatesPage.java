package com.example.api.pages;

import com.example.api.Html;
import com.example.application.FrameworkDirectoryView.FrameworkRow;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Frameworks discovery turned up that nobody asked about.
 *
 * <p>This page is the fix for the failure that motivated the whole system: a comparison bounded by
 * what one person already knew.
 */
public final class CandidatesPage {

  private CandidatesPage() {}

  public static String render(List<FrameworkRow> proposals, List<FrameworkRow> rejected, Instant now) {
    var body = new StringBuilder();

    body.append(
      "<form method=\"post\" action=\"/discovery/run\">"
      + "<input type=\"text\" name=\"topic\" placeholder=\"agentic frameworks\" required> "
      + "<button type=\"submit\">Run discovery</button></form>"
    );

    body.append("<h2>Awaiting a decision</h2>");
    if (proposals.isEmpty()) {
      body.append("<p>Nothing is waiting on you.</p>");
    } else {
      for (var proposal : proposals) {
        body
          .append("<div class=\"evidence\"><strong>")
          .append(Html.esc(proposal.displayName()))
          .append("</strong> <span class=\"meta\">")
          .append(Html.esc(proposal.publisher()))
          .append("</span><p>")
          .append(Html.esc(proposal.rationale()))
          .append("</p><p class=\"meta\">found under &ldquo;")
          .append(Html.esc(proposal.topic()))
          .append("&rdquo;")
          .append(pending(proposal.proposedAt(), now))
          .append("</p>")
          .append(forms(proposal.frameworkId()))
          .append("</div>");
      }
    }

    if (!rejected.isEmpty()) {
      body.append("<h2>Previously declined</h2><div class=\"scroll\"><table>");
      body.append("<tr><th>Framework</th><th>Reason</th></tr>");
      for (var row : rejected) {
        body
          .append("<tr><td>")
          .append(Html.esc(row.displayName()))
          .append("</td><td>")
          .append(Html.esc(row.stateReason()))
          .append("</td></tr>");
      }
      body.append("</table></div>");
      body.append(
        "<p class=\"meta\">Declined candidates are kept so discovery does not propose them again.</p>"
      );
    }

    return Html.page("Candidates", body.toString(), "");
  }

  private static String forms(String frameworkId) {
    var id = Html.esc(frameworkId);
    return "<form method=\"post\" action=\"/candidates/" + id + "/accept\">"
      + "<button type=\"submit\">Accept and research</button></form> "
      + "<form method=\"post\" action=\"/candidates/" + id + "/reject\">"
      + "<input type=\"text\" name=\"reason\" placeholder=\"Why not?\" required> "
      + "<button type=\"submit\">Decline</button></form>";
  }

  private static String pending(String proposedAt, Instant now) {
    if (proposedAt == null || proposedAt.isEmpty()) return "";
    var days = Duration.between(Instant.parse(proposedAt), now).toDays();
    return " · pending " + days + (days == 1 ? " day" : " days");
  }
}

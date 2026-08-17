package com.example.api.pages;

import com.example.api.Html;
import java.util.List;

/**
 * Research in flight.
 *
 * <p>Refreshes itself with a meta refresh rather than a stream. Server-sent events and WebSockets
 * both need client-side scripting, and this console has none by design.
 */
public final class ActivityPage {

  private ActivityPage() {}

  public static final int REFRESH_SECONDS = 10;

  public static String render(List<Running> running) {
    var body = new StringBuilder();

    if (running.isEmpty()) {
      body.append("<p>Nothing is running. This page refreshes itself every ")
        .append(REFRESH_SECONDS)
        .append(" seconds.</p>");
    } else {
      body.append("<div class=\"scroll\"><table>");
      body.append("<tr><th>Framework</th><th>Dimension</th><th>Status</th><th>Started</th></tr>");
      for (var task : running) {
        body
          .append("<tr><td>")
          .append(Html.esc(task.frameworkId()))
          .append("</td><td>")
          .append(Html.esc(task.dimensionId() == null ? "all dimensions" : task.dimensionId()))
          .append("</td><td>")
          .append(Html.esc(task.status()))
          .append("</td><td>")
          .append(Html.esc(task.startedAt()))
          .append("</td></tr>");
      }
      body.append("</table></div>");
    }

    return Html.page("Activity", body.toString(), "", REFRESH_SECONDS);
  }

  public record Running(String taskId, String frameworkId, String dimensionId, String status, String startedAt) {}
}

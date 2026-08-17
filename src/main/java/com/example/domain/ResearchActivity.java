package com.example.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The research runs the console knows about.
 *
 * <p>Task durability belongs to the runtime; this record only remembers which task ids were started
 * and what they were for, so a person can be told what is happening. Bounded on purpose: a list
 * that only ever appends would grow until it stopped replicating.
 */
public record ResearchActivity(List<TrackedTask> recent) {

  /** How many recent runs are remembered. Older entries fall off; the tasks themselves persist. */
  public static final int MAX_TRACKED = 50;

  public ResearchActivity {
    recent = List.copyOf(recent == null ? List.of() : recent);
  }

  public static ResearchActivity empty() {
    return new ResearchActivity(List.of());
  }

  public ResearchActivity started(TrackedTask task) {
    var next = new ArrayList<TrackedTask>();
    next.add(task);
    for (var existing : recent) {
      if (existing.taskId().equals(task.taskId())) continue;
      if (next.size() >= MAX_TRACKED) break;
      next.add(existing);
    }
    return new ResearchActivity(next);
  }

  /**
   * One started run. Newest first.
   *
   * @param kind which task definition it was, so its status can be read back with the right type
   * @param subject the framework or discovery topic the run is about
   */
  public record TrackedTask(String taskId, Kind kind, String subject, Instant startedAt) {
    public TrackedTask {
      if (taskId == null || taskId.isBlank()) {
        throw new IllegalArgumentException("a tracked task needs its id");
      }
    }
  }

  public enum Kind {
    RESEARCH_FRAMEWORK,
    DISCOVER_CANDIDATES
  }
}

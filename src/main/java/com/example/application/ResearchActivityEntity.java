package com.example.application;

import akka.Done;
import akka.javasdk.annotations.Component;
import akka.javasdk.keyvalueentity.KeyValueEntity;
import com.example.domain.ResearchActivity;

/**
 * Remembers which research runs were started, so the console can report work in progress.
 *
 * <p>A single instance under {@link #ID}. It holds task ids and their subjects, not results: the
 * runtime already owns task state, and duplicating it here would create a second version of the
 * truth that could disagree with the first.
 */
@Component(id = "research-activity")
public class ResearchActivityEntity extends KeyValueEntity<ResearchActivity> {

  public static final String ID = "recent";

  @Override
  public ResearchActivity emptyState() {
    return ResearchActivity.empty();
  }

  public Effect<Done> started(ResearchActivity.TrackedTask task) {
    return effects().updateState(currentState().started(task)).thenReply(Done.getInstance());
  }

  public ReadOnlyEffect<ResearchActivity> get() {
    return effects().reply(currentState());
  }
}

package com.example.application;

import akka.Done;
import akka.javasdk.annotations.Component;
import akka.javasdk.annotations.TypeName;
import akka.javasdk.eventsourcedentity.EventSourcedEntity;
import com.example.domain.Rubric;

/**
 * The criteria every framework is judged against.
 *
 * <p>A single instance, keyed {@code active}. Versioned rather than mutable: comparisons pin the
 * version they were produced under, so criteria can grow — a regulated-industry set, for example —
 * without invalidating what has already been published.
 */
@Component(id = "rubric")
public class RubricEntity extends EventSourcedEntity<Rubric, RubricEntity.RubricEvent> {

  public static final String ID = "active";

  @Override
  public Rubric emptyState() {
    return Rubric.empty();
  }

  public Effect<Done> addDimension(Rubric.Dimension dimension) {
    // Decided here, before the event exists. applyEvent must stay total so replay cannot fail.
    if (currentState().alreadyHas(dimension.dimensionId())) {
      return effects().reply(Done.getInstance());
    }
    return effects()
      .persist(new RubricEvent.DimensionAdded(dimension))
      .thenReply(s -> Done.getInstance());
  }

  /** Stops a dimension being assessed without removing it, so historical ratings stay readable. */
  public Effect<Done> retireDimension(String dimensionId) {
    if (currentState().find(dimensionId).isEmpty()) {
      return effects().error("No such dimension: " + dimensionId);
    }
    return effects()
      .persist(new RubricEvent.DimensionRetired(dimensionId))
      .thenReply(s -> Done.getInstance());
  }

  public ReadOnlyEffect<Rubric> get() {
    return effects().reply(currentState());
  }

  @Override
  public Rubric applyEvent(RubricEvent event) {
    return switch (event) {
      case RubricEvent.DimensionAdded e -> currentState().appended(e.dimension());
      case RubricEvent.DimensionRetired e -> currentState().retire(e.dimensionId());
    };
  }

  public sealed interface RubricEvent {
    @TypeName("rubric-dimension-added")
    record DimensionAdded(Rubric.Dimension dimension) implements RubricEvent {}

    @TypeName("rubric-dimension-retired")
    record DimensionRetired(String dimensionId) implements RubricEvent {}
  }
}

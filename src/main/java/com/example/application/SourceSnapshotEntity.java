package com.example.application;

import akka.Done;
import akka.javasdk.annotations.Component;
import akka.javasdk.keyvalueentity.KeyValueEntity;
import com.example.domain.SourceSnapshot;

/**
 * What was retrieved from one source at one moment.
 *
 * <p>Write-once. A re-fetch stores a new snapshot under a new id rather than updating this one,
 * which is what lets a quote be checked against exactly the text it was drawn from, and lets a
 * comparison produced months ago be regenerated with the same values.
 */
@Component(id = "source-snapshot")
public class SourceSnapshotEntity extends KeyValueEntity<SourceSnapshot> {

  public Effect<Done> store(SourceSnapshot snapshot) {
    if (currentState() != null) {
      // Idempotent rather than an error: retries are normal, and the stored text is authoritative.
      return effects().reply(Done.getInstance());
    }
    return effects().updateState(snapshot).thenReply(Done.getInstance());
  }

  public ReadOnlyEffect<SourceSnapshot> get() {
    return effects().reply(currentState());
  }
}

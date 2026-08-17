package com.example.domain;

import akka.javasdk.annotations.TypeName;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

/**
 * What the system concluded about one framework on one dimension.
 *
 * <p>Modelled as a sum type so that "we do not know" cannot be mistaken for a low grade. The two
 * unknown variants are deliberately distinct: {@link UnknownNoSource} is a gap in what the
 * ecosystem has published, while {@link UnknownInaccessible} is a retrieval problem this system
 * can fix. Collapsing them would hide fixable failures inside a genuine finding.
 */
// Carried inside commands and events as a field rather than as a top-level payload, so Jackson
// needs the discriminator written into the JSON itself; Akka's @TypeName only labels the envelope.
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
@JsonSubTypes({
  @JsonSubTypes.Type(value = AssessmentOutcome.Graded.class, name = "graded"),
  @JsonSubTypes.Type(value = AssessmentOutcome.UnknownNoSource.class, name = "unknown-no-source"),
  @JsonSubTypes.Type(
    value = AssessmentOutcome.UnknownInaccessible.class,
    name = "unknown-inaccessible"
  ),
  @JsonSubTypes.Type(value = AssessmentOutcome.Contradicted.class, name = "contradicted")
})
public sealed interface AssessmentOutcome {
  /** True only for {@link Graded} — the sole variant that may participate in a ranking. */
  default boolean isGraded() {
    return false;
  }

  /** Evidence supporting this outcome; empty for the unknown variants. */
  default List<Evidence> evidence() {
    return List.of();
  }

  /** Text shown in a matrix cell. */
  String display();

  @TypeName("graded")
  record Graded(Grade grade, List<Evidence> evidence) implements AssessmentOutcome {
    public Graded {
      if (grade == null) throw new IllegalArgumentException("graded outcome needs a grade");
      if (evidence == null || evidence.isEmpty()) {
        throw new IllegalArgumentException(
          "a graded outcome without evidence is exactly what this system exists to prevent"
        );
      }
      evidence = List.copyOf(evidence);
    }

    @Override
    public boolean isGraded() {
      return true;
    }

    @Override
    public String display() {
      return switch (grade) {
        case ABSENT -> "Absent";
        case PARTIAL -> "Partial";
        case SUPPORTED -> "Supported";
        case FIRST_CLASS -> "First class";
      };
    }
  }

  /** Sources were read; none of them addressed this dimension. */
  @TypeName("unknown-no-source")
  record UnknownNoSource() implements AssessmentOutcome {
    @Override
    public String display() {
      return "Unknown — no source found";
    }
  }

  /** Sources could not be read. A different problem, with a different fix. */
  @TypeName("unknown-inaccessible")
  record UnknownInaccessible(String reason) implements AssessmentOutcome {
    public UnknownInaccessible {
      if (reason == null || reason.isBlank()) {
        throw new IllegalArgumentException("an inaccessible source must say why");
      }
    }

    @Override
    public String display() {
      return "Unknown — source unreachable";
    }
  }

  /** Sources disagree. Both are kept; neither is chosen on the reader's behalf. */
  @TypeName("contradicted")
  record Contradicted(List<Evidence> conflicting) implements AssessmentOutcome {
    public Contradicted {
      if (conflicting == null || conflicting.size() < 2) {
        throw new IllegalArgumentException("a contradiction needs at least two sources");
      }
      conflicting = List.copyOf(conflicting);
    }

    @Override
    public List<Evidence> evidence() {
      return conflicting;
    }

    @Override
    public String display() {
      return "Conflicting sources";
    }
  }
}

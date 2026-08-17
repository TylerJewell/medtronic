package com.example.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * The versioned set of criteria applied identically to every framework.
 *
 * <p>Uniformity is the point: a comparison where candidates are judged on different criteria is not
 * a comparison. Versioning is what lets the criteria grow — adding regulated-industry dimensions,
 * for instance — without invalidating comparisons already produced under an earlier version.
 */
public record Rubric(int version, List<Dimension> dimensions) {

  public Rubric {
    dimensions = List.copyOf(dimensions == null ? List.of() : dimensions);
  }

  public static Rubric empty() {
    return new Rubric(0, List.of());
  }

  /**
   * Adds a dimension, producing the next version. Existing dimensions are never altered, so a
   * comparison pinned to an earlier version stays renderable.
   */
  public Rubric withDimension(Dimension dimension) {
    if (dimensions.stream().anyMatch(d -> d.dimensionId().equals(dimension.dimensionId()))) {
      throw new IllegalArgumentException("dimension already present: " + dimension.dimensionId());
    }
    var next = new ArrayList<>(dimensions);
    next.add(dimension);
    return new Rubric(version + 1, next);
  }

  /**
   * Retires a dimension without removing it. Removal would strand historical assessments that
   * reference it, so a retired dimension stops being assessed but stays readable.
   */
  public Rubric retire(String dimensionId) {
    var next = dimensions
      .stream()
      .map(d -> d.dimensionId().equals(dimensionId) ? d.retired() : d)
      .toList();
    return new Rubric(version + 1, next);
  }

  public List<Dimension> active() {
    return dimensions.stream().filter(Dimension::active).toList();
  }

  public java.util.Optional<Dimension> find(String dimensionId) {
    return dimensions.stream().filter(d -> d.dimensionId().equals(dimensionId)).findFirst();
  }

  /**
   * One criterion. The definition is injected into the analyst's instructions, so it has to read as
   * a question a careful reader could answer from documentation, not as a label.
   */
  public record Dimension(String dimensionId, String name, String definition, boolean active) {
    public Dimension {
      if (dimensionId == null || dimensionId.isBlank()) {
        throw new IllegalArgumentException("a dimension needs an id");
      }
      if (definition == null || definition.isBlank()) {
        throw new IllegalArgumentException(
          "a dimension without a definition cannot be assessed consistently across frameworks"
        );
      }
    }

    public static Dimension of(String dimensionId, String name, String definition) {
      return new Dimension(dimensionId, name, definition, true);
    }

    public Dimension retired() {
      return new Dimension(dimensionId, name, definition, false);
    }
  }
}

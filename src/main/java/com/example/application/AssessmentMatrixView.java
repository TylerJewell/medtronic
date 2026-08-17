package com.example.application;

import akka.javasdk.annotations.Component;
import akka.javasdk.annotations.Consume;
import akka.javasdk.annotations.Query;
import akka.javasdk.view.TableUpdater;
import akka.javasdk.view.View;
import com.example.domain.AssessmentEvent;
import com.example.domain.AssessmentOutcome;
import java.util.List;

/**
 * Every rating, flattened for the matrix.
 *
 * <p>Rows carry the rendered display text and a grade name rather than the outcome object, because
 * the console must never re-derive a conclusion while drawing it. What is shown is what was
 * recorded.
 */
@Component(id = "assessment-matrix")
public class AssessmentMatrixView extends View {

  @Consume.FromEventSourcedEntity(AssessmentEntity.class)
  public static class Updater extends TableUpdater<AssessmentRow> {

    public Effect<AssessmentRow> onEvent(AssessmentEvent event) {
      return switch (event) {
        case AssessmentEvent.AssessmentRecorded e -> effects()
          .updateRow(
            row(e.frameworkId(), e.dimensionId(), e.rubricVersion(), e.outcome(),
                e.assessedAt().toString(), 1, false, null)
          );
        case AssessmentEvent.AssessmentSuperseded e -> effects()
          .updateRow(
            row(e.frameworkId(), e.dimensionId(), rowState().rubricVersion(), e.after(),
                e.detectedAt().toString(), rowState().revision() + 1, false, null)
          );
        case AssessmentEvent.AssessmentOverridden e -> effects()
          .updateRow(
            row(e.frameworkId(), e.dimensionId(), rowState().rubricVersion(), e.outcome(),
                rowState().assessedAt(), rowState().revision(), true, e.author())
          );
        // The rating stands; only its confidence changed, and that is shown on the cell page.
        case AssessmentEvent.AssessmentMarkedUnverifiable e -> effects().ignore();
      };
    }

    private static AssessmentRow row(
      String frameworkId,
      String dimensionId,
      int rubricVersion,
      AssessmentOutcome outcome,
      String assessedAt,
      long revision,
      boolean overridden,
      String overrideAuthor
    ) {
      var grade = outcome instanceof AssessmentOutcome.Graded g ? g.grade().name() : null;
      return new AssessmentRow(
        frameworkId + ":" + dimensionId,
        frameworkId,
        dimensionId,
        rubricVersion,
        grade,
        outcome.display(),
        outcome.isGraded(),
        outcome.evidence().size(),
        assessedAt,
        revision,
        overridden,
        overrideAuthor
      );
    }
  }

  @Query("SELECT * AS assessments FROM assessment_matrix WHERE frameworkId = :frameworkId")
  public QueryEffect<AssessmentRows> byFramework(String frameworkId) {
    return queryResult();
  }

  @Query("SELECT * AS assessments FROM assessment_matrix")
  public QueryEffect<AssessmentRows> all() {
    return queryResult();
  }

  public record AssessmentRow(
    String id,
    String frameworkId,
    String dimensionId,
    int rubricVersion,
    String grade,
    String display,
    boolean graded,
    int evidenceCount,
    String assessedAt,
    long revision,
    boolean overridden,
    String overrideAuthor
  ) {}

  public record AssessmentRows(List<AssessmentRow> assessments) {}
}

package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.MathExpressions.percentile;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestPercentileExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/percentileExpression/computeEachStudentSScoreQuartiles
     */
    @Test
    @DisplayName("Compute Each Student's Score Quartiles")
    public void testComputeEachStudentSScoreQuartiles() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().suppressId().include("studentId").include("testPercentiles", percentile("$scores", List.of(0.25, 0.5, 0.75)))));
    }
}

package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.MathExpressions.median;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestMedianExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/medianExpression/computeEachStudentSMedianScore
     */
    @Test
    @DisplayName("Compute Each Student's Median Score")
    public void testComputeEachStudentSMedianScore() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().suppressId().include("studentId").include("testMedians", median("$scores"))));
    }
}

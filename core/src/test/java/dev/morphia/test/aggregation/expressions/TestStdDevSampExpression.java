package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.WindowExpressions.stdDevSamp;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestStdDevSampExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/stdDevSampExpression/computeTheSampleStandardDeviationOfEachStudentSScores
     */
    @Test
    @DisplayName("Compute the Sample Standard Deviation of Each Student's Scores")
    public void testComputeTheSampleStandardDeviationOfEachStudentSScores() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().suppressId().include("studentId").include("scoreStdDev", stdDevSamp("$scores"))));
    }
}

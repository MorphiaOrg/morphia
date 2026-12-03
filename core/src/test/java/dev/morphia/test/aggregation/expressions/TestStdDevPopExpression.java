package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.WindowExpressions.stdDevPop;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestStdDevPopExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/stdDevPopExpression/computeThePopulationStandardDeviationOfEachStudentSScores
     */
    @Test
    @DisplayName("Compute the Population Standard Deviation of Each Student's Scores")
    public void testComputeThePopulationStandardDeviationOfEachStudentSScores() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().suppressId().include("studentId").include("scoreStdDev", stdDevPop("$scores"))));
    }
}

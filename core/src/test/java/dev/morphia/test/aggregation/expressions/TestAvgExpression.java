package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestAvgExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/avgExpression/averageEachStudentSQuizzesLabsAndExams
     */
    @Test
    @DisplayName("Average Each Student's Quizzes, Labs and Exams")
    public void testAverageEachStudentSQuizzesLabsAndExams() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().include("quizAvg", avg("$quizzes")).include("labAvg", avg("$labs"))
                        .include("examAvg", avg("$final", "$midterm"))));
    }
}

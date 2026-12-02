package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.MathExpressions.sigmoid;
import static dev.morphia.aggregation.stages.Set.set;

public class TestSigmoid extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/sigmoid/scaleScoresWithASigmoid
     */
    @Test
    @DisplayName("Scale Scores with a Sigmoid")
    public void testScaleScoresWithASigmoid() {
        testPipeline((aggregation) -> aggregation
                .pipeline(set().field("scaled", sigmoid("$score"))));
    }
}

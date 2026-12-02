package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.MathExpressions.similarityDotProduct;
import static dev.morphia.aggregation.stages.Projection.project;

public class TestSimilarityDotProduct extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/similarityDotProduct/computeRawAndNormalizedDotProducts
     */
    @Test
    @DisplayName("Compute Raw and Normalized Dot Products")
    public void testComputeRawAndNormalizedDotProducts() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .include("raw", similarityDotProduct("$a", "$b"))
                        .include("normalized", similarityDotProduct("$a", "$b").score(true))));
    }
}

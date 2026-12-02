package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.MathExpressions.similarityEuclidean;
import static dev.morphia.aggregation.stages.Projection.project;

public class TestSimilarityEuclidean extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/similarityEuclidean/computeRawAndNormalizedEuclideanDistances
     */
    @Test
    @DisplayName("Compute Raw and Normalized Euclidean Distances")
    public void testComputeRawAndNormalizedEuclideanDistances() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .include("raw", similarityEuclidean("$a", "$b"))
                        .include("normalized", similarityEuclidean("$a", "$b").score(true))));
    }
}

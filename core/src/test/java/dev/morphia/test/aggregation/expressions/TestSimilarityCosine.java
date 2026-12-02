package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.MathExpressions.similarityCosine;
import static dev.morphia.aggregation.stages.Projection.project;

public class TestSimilarityCosine extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/similarityCosine/computeRawAndNormalizedCosineSimilarity
     */
    @Test
    @DisplayName("Compute Raw and Normalized Cosine Similarity")
    public void testComputeRawAndNormalizedCosineSimilarity() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .include("raw", similarityCosine("$a", "$b"))
                        .include("normalized", similarityCosine("$a", "$b").score(true))));
    }
}

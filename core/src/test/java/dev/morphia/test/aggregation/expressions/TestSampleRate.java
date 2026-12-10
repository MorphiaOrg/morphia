package dev.morphia.test.aggregation.expressions;

import dev.morphia.aggregation.stages.Count;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.Miscellaneous.sampleRate;
import static dev.morphia.aggregation.stages.Match.match;

public class TestSampleRate extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/sampleRate/countARandomSample
     *
     */
    @Test
    @DisplayName("Count a Random Sample")
    public void testCountARandomSample() {
        testPipeline((aggregation) -> aggregation.pipeline(match(sampleRate(0.33)), Count.count("numMatches")));
    }
}

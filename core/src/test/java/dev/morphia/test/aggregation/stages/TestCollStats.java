package dev.morphia.test.aggregation.stages;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.CollectionStats.collStats;

public class TestCollStats extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/stages/collStats/count
     */
    @Test
    @DisplayName("count")
    public void testCount() {
        testPipeline((aggregation) -> aggregation.pipeline(collStats().count(true)));
    }

    /**
     * test data: dev/morphia/test/aggregation/stages/collStats/latencyStats
     */
    @Test
    @DisplayName("latencyStats")
    public void testLatencyStats() {
        testPipeline((aggregation) -> aggregation.pipeline(collStats().histogram(true)));
    }

    /**
     * test data: dev/morphia/test/aggregation/stages/collStats/collStatsOnShardedCollections
     */
    @Test
    @DisplayName("$collStats on Sharded Collections")
    public void testCollStatsOnShardedCollections() {
        testPipeline((aggregation) -> aggregation.pipeline(collStats().count(true)));
    }
}

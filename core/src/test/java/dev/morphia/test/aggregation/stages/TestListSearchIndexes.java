package dev.morphia.test.aggregation.stages;

import dev.morphia.aggregation.AggregationException;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.ListSearchIndexes.listSearchIndexes;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The documented examples query the {@code sample_mflix} dataset, which the tests don't load, so their scenarios compare Morphia's
 * serialization with the documented pipeline and skip running it. The regular test servers have no MongoDB Search and reject
 * {@code $listSearchIndexes} with {@code SearchNotEnabled}: {@link dev.morphia.test.atlas.TestAtlasListSearchIndexes} runs the stage
 * against Atlas Local.
 */
public class TestListSearchIndexes extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/stages/listSearchIndexes/returnAllSearchIndexes
     *
     */
    @Test
    @DisplayName("Return All Search Indexes")
    public void testReturnAllSearchIndexes() {
        testPipeline((aggregation) -> aggregation.pipeline(listSearchIndexes()));
    }

    /**
     * test data: dev/morphia/test/aggregation/stages/listSearchIndexes/returnASingleSearchIndexByName
     *
     */
    @Test
    @DisplayName("Return a Single Search Index by Name")
    public void testReturnASingleSearchIndexByName() {
        testPipeline((aggregation) -> aggregation.pipeline(listSearchIndexes().name("synonym-mappings")));
    }

    /**
     * test data: dev/morphia/test/aggregation/stages/listSearchIndexes/returnASingleSearchIndexById
     *
     */
    @Test
    @DisplayName("Return a Single Search Index by id")
    public void testReturnASingleSearchIndexById() {
        testPipeline((aggregation) -> aggregation.pipeline(listSearchIndexes().id("6524096020da840844a4c4a7")));
    }

    @Test
    public void testConflictingOptions() {
        assertThrows(AggregationException.class, () -> listSearchIndexes().id("6524096020da840844a4c4a7").name("synonym-mappings"));
        assertThrows(AggregationException.class, () -> listSearchIndexes().name("synonym-mappings").id("6524096020da840844a4c4a7"));
    }
}

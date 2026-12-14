package dev.morphia.test.aggregation.stages;

import dev.morphia.test.aggregation.AggregationTest;
import dev.morphia.test.aggregation.model.Author;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.stages.CollectionStats.collStats;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class TestCollectionStats extends AggregationTest {
    @Test
    public void testCollectionStats() {
        getDs().save(new Author());
        Document stats = getDs().aggregate(Author.class)
                .collStats(collStats()
                        .histogram(true)
                        .scale(42)
                        .count(true))
                .execute(Document.class)
                .tryNext();
        assertNotNull(stats);
    }
}

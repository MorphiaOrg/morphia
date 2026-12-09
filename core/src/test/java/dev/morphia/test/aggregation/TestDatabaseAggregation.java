package dev.morphia.test.aggregation;

import java.util.List;

import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.Population;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Documents.documents;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.gt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class TestDatabaseAggregation extends TestBase {
    @BeforeEach
    public void versionCheck() {
        checkMinServerVersion(ServerVersion.V6_0);
    }

    @Test
    public void testDocuments() {
        // the server rejects $documents on a collection: "'$documents' can only be run with {aggregate: 1}"
        List<Document> results = getDs().aggregateDatabase(Document.class, aggregationOptions())
                .pipeline(documents(document("x", 10), document("x", 2), document("x", 5)),
                        match(gt("x", 4)))
                .iterator()
                .toList();

        assertEquals(List.of(new Document("x", 10), new Document("x", 5)), results);
    }

    @Test
    public void testMapsToTargetType() {
        List<Population> results = getDs().aggregateDatabase(Population.class, aggregationOptions())
                .pipeline(documents(document("_id", "NY").field("totalPop", 100L)))
                .iterator()
                .toList();

        assertEquals(1, results.size());
        assertEquals("NY", results.get(0).getState());
        assertEquals(100L, results.get(0).getPopulation());
    }

    @Test
    public void testInTransaction() {
        checkForReplicaSet();
        List<Document> results = getDs().withTransaction(session -> session.aggregateDatabase(Document.class, aggregationOptions())
                .pipeline(documents(document("x", 1)))
                .iterator()
                .toList());

        assertEquals(List.of(new Document("x", 1)), results);
    }

    @Test
    public void testRejectsCollection() {
        assertThrows(IllegalArgumentException.class,
                () -> getDs().aggregateDatabase(Document.class, aggregationOptions().collection("cities")));
    }

    @Test
    public void testRejectsDatabaseOnCollectionAggregation() {
        assertThrows(IllegalArgumentException.class,
                () -> getDs().aggregate(Population.class, aggregationOptions().database("admin")));
    }
}

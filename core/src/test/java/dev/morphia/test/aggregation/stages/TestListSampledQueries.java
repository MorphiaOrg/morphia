package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import com.mongodb.client.MongoCollection;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ListSampledQueries.listSampledQueries;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $listSampledQueries} runs only as the first stage of a database-level aggregation ({@code aggregate: 1}) on the
 * {@code admin} database, which Morphia's collection-bound aggregations don't issue, so each test checks the stage's BSON and then
 * runs that BSON through the driver against {@code admin}. A server samples queries only once {@code configureQueryAnalyzer} is
 * set and writes the samples out only every few minutes, so the tests store a sample record of their own in
 * {@code config.sampledQueries}, the collection the stage reads, rather than wait for one.
 */
public class TestListSampledQueries extends TestBase {
    private final UUID sampleId = UUID.randomUUID();

    @BeforeEach
    public void requirements() {
        checkMinServerVersion(ServerVersion.V7_0);
        assumeTrue(isReplicaSet(), "$listSampledQueries needs a replica set or a sharded cluster");
        samples().insertOne(new Document("_id", sampleId)
                .append("ns", "social.post")
                .append("collectionUuid", UUID.randomUUID())
                .append("cmdName", "find")
                .append("cmd", new Document("filter", new Document("author", "Ann")))
                .append("expireAt", new Date(System.currentTimeMillis() + 3_600_000)));
    }

    @AfterEach
    public void removeSample() {
        samples().deleteOne(new Document("_id", sampleId));
    }

    @Test
    public void testListSampledQueriesForAllCollections() {
        assertListed(run(listSampledQueries(), "{ $listSampledQueries: { } }"));
    }

    @Test
    public void testListSampledQueriesForASpecificCollection() {
        List<Document> results = run(listSampledQueries().namespace("social.post"),
                "{ $listSampledQueries: { namespace: \"social.post\" } }");
        assertListed(results);
        results.forEach(sample -> assertEquals("social.post", sample.getString("ns"), sample::toJson));
        assertTrue(run(listSampledQueries().namespace("social.comment"), "{ $listSampledQueries: { namespace: \"social.comment\" } }")
                .stream().noneMatch(sample -> sampleId.equals(sample.get("_id"))));
    }

    private void assertListed(List<Document> results) {
        assertTrue(results.stream().anyMatch(sample -> sampleId.equals(sample.get("_id"))), results::toString);
    }

    private MongoCollection<Document> samples() {
        return getMongoClient().getDatabase("config").getCollection("sampledQueries");
    }

    private List<Document> run(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        assertEquals(of(Document.parse(expected)), pipeline);
        return getMongoClient().getDatabase("admin").aggregate(pipeline).into(new ArrayList<>());
    }
}

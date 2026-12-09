package dev.morphia.test.aggregation.stages;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.mongodb.client.MongoDatabase;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.QueryStats.queryStats;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $queryStats} runs only as the first stage of a database-level aggregation ({@code aggregate: 1}) on the {@code admin}
 * database, which Morphia's collection-bound aggregations don't issue, so each test checks the stage's BSON and then runs that BSON
 * through the driver's database-level aggregate.
 */
public class TestQueryStats extends TestBase {
    private static final String COLLECTION = "queryStatsExample";

    @Test
    public void testQueryStats() {
        List<Document> pipeline = pipeline(queryStats(), "{ $queryStats: { } }");

        List<Document> namespaces = withQueryStats(pipeline).stream()
                .map(stats -> stats.get("key", Document.class).get("queryShape", Document.class).get("cmdNs", Document.class))
                .toList();
        assertTrue(namespaces.contains(new Document("db", getDatabase().getName()).append("coll", COLLECTION)),
                namespaces::toString);
    }

    @Test
    public void testTransformIdentifiers() {
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        List<Document> pipeline = pipeline(queryStats().transformIdentifiers("hmac-sha-256", key),
                """
                        { $queryStats: { transformIdentifiers: { algorithm: "hmac-sha-256",
                            hmacKey: { $binary: { base64: "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=", subType: "08" } } } } }""");

        List<Document> stats = withQueryStats(pipeline);
        assertFalse(stats.isEmpty());
        stats.forEach(entry -> assertFalse(entry.toJson().contains(COLLECTION), entry::toJson));
    }

    /**
     * The server records query statistics only once {@code internalQueryStatsRateLimit} allows it, which self-managed deployments
     * leave at 0, and from 9.0 it also samples only {@code internalQueryStatsSampleRate} of the queries (1% by default). So this
     * lifts the limit and records every query, runs a query to record, runs the pipeline and then restores both settings.
     */
    private List<Document> withQueryStats(List<Document> pipeline) {
        checkMinServerVersion(ServerVersion.V7_1);
        MongoDatabase admin = getDatabase("admin");
        Object rateLimit = setParameter(admin, "internalQueryStatsRateLimit", -1);
        Object sampleRate = serverIsAtLeastVersion(ServerVersion.V9_0) ? setParameter(admin, "internalQueryStatsSampleRate", 1.0)
                : null;
        try {
            getDatabase().getCollection(COLLECTION).find(new Document("item", "abc")).into(new ArrayList<>());
            return admin.aggregate(pipeline).into(new ArrayList<>());
        } finally {
            setParameter(admin, "internalQueryStatsRateLimit", rateLimit);
            if (sampleRate != null) {
                setParameter(admin, "internalQueryStatsSampleRate", sampleRate);
            }
        }
    }

    /**
     * @return the parameter's previous value
     */
    private static Object setParameter(MongoDatabase admin, String name, Object value) {
        return admin.runCommand(new Document("setParameter", 1).append(name, value)).get("was");
    }

    private List<Document> pipeline(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        // the pipeline holds the key as a BsonBinary and the parsed document as a Binary, so compare their JSON
        assertEquals(1, pipeline.size());
        assertEquals(Document.parse(expected).toJson(), pipeline.get(0).toJson());
        return pipeline;
    }
}

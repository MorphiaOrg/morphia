package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.QuerySettings.querySettings;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code $querySettings} runs only as the first stage of a database-level aggregation ({@code aggregate: 1}), which Morphia's
 * collection-bound aggregations don't issue, so each test checks the stage's BSON and then runs that BSON through the driver's
 * database-level aggregate.
 */
public class TestQuerySettings extends TestBase {
    @Test
    public void testQuerySettings() {
        List<Document> pipeline = pipeline(querySettings(), "{ $querySettings: { } }");
        checkMinServerVersion(ServerVersion.V8_0);
        getDatabase().aggregate(pipeline).into(new ArrayList<>());
    }

    @Test
    public void testShowDebugQueryShape() {
        List<Document> pipeline = pipeline(querySettings().showDebugQueryShape(true),
                "{ $querySettings: { showDebugQueryShape: true } }");
        checkMinServerVersion(ServerVersion.V8_0);
        // the server only stores query settings on a replica set or sharded cluster
        checkForReplicaSet();

        String collection = "querySettingsExample";
        getDatabase().getCollection(collection).insertOne(new Document("_id", 1).append("orderDate", 1));
        Document representativeQuery = new Document("find", collection)
                .append("filter", new Document("orderDate", 1))
                .append("$db", getDatabase().getName());
        Document admin = new Document("setQuerySettings", representativeQuery)
                .append("settings", new Document("queryFramework", "classic"));
        String hash = getDatabase("admin").runCommand(admin).getString("queryShapeHash");
        try {
            Document settings = getDatabase().aggregate(pipeline).into(new ArrayList<>()).stream()
                    .filter(document -> hash.equals(document.getString("queryShapeHash")))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No query settings returned for " + hash));
            assertEquals("classic", settings.get("settings", Document.class).getString("queryFramework"));
            assertEquals(collection, settings.get("debugQueryShape", Document.class)
                    .get("cmdNs", Document.class).getString("coll"), settings::toJson);
        } finally {
            getDatabase("admin").runCommand(new Document("removeQuerySettings", hash));
        }
    }

    private List<Document> pipeline(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        assertEquals(of(Document.parse(expected)), pipeline);
        return pipeline;
    }
}

package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.ShardKey;
import dev.morphia.annotations.ShardKeys;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ListClusterCatalog.listClusterCatalog;
import static dev.morphia.mapping.ShardKeyType.HASHED;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $listClusterCatalog} runs only as the first stage of a database-level aggregation ({@code aggregate: 1}), which Morphia's
 * collection-bound aggregations don't issue, so each test checks the stage's BSON and then runs that BSON through the driver's
 * database-level aggregate on the test database.
 */
public class TestListClusterCatalog extends TestBase {
    @BeforeEach
    public void setUp() {
        checkMinServerVersion(ServerVersion.V8_0_10);
        getDatabase().getCollection("movies").insertOne(new Document("title", "The Matrix"));
    }

    @Test
    public void testListInformationFromAllCollections() {
        Document movies = movies(run(listClusterCatalog(), "{ $listClusterCatalog: { } }"));
        assertEquals("collection", movies.getString("type"), movies::toJson);
    }

    @Test
    public void testShards() {
        Document movies = movies(run(listClusterCatalog().shards(true), "{ $listClusterCatalog: { shards: true } }"));
        assertTrue(movies.containsKey("shards"), movies::toJson);
    }

    @Test
    public void testBalancingConfiguration() {
        // The balancing fields appear only on sharded collections, so this runs against a sharded cluster.
        withSharding(() -> {
            // against -Dmongodb=local this is the shared default database, which nothing cleans up between runs
            getDatabase().getCollection("movies").drop();
            getDatabase().createCollection("movies");
            getMapper().map(Movie.class);
            getDs().shardCollections();

            Document movies = movies(run(listClusterCatalog().balancingConfiguration(true),
                    "{ $listClusterCatalog: { balancingConfiguration: true } }"));
            assertEquals(true, movies.getBoolean("sharded"), movies::toJson);
            assertTrue(movies.containsKey("balancingEnabled"), movies::toJson);
        });
    }

    private Document movies(List<Document> results) {
        String ns = getDatabase().getName() + ".movies";
        return results.stream()
                .filter(collection -> ns.equals(collection.getString("ns")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no entry for " + ns + " in " + results));
    }

    private List<Document> run(Stage stage, String expected) {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(stage)).pipeline();
        assertEquals(of(Document.parse(expected)), pipeline);
        return getDatabase().aggregate(pipeline).into(new ArrayList<>());
    }

    @Entity("movies")
    @ShardKeys(@ShardKey(value = "_id", type = HASHED))
    private static class Movie {
        @Id
        private ObjectId id;
    }
}

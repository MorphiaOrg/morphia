package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import com.mongodb.client.MongoDatabase;

import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ShardedDataDistribution.shardedDataDistribution;
import static java.util.List.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code $shardedDataDistribution} runs only on a {@code mongos}, as the first stage of a database-level aggregation
 * ({@code aggregate: 1}) on the {@code admin} database, which Morphia's collection-bound aggregations don't issue. The test checks the
 * stage's BSON and then runs that BSON through the driver's database-level aggregate on a sharded cluster.
 */
public class TestShardedDataDistribution extends TestBase {
    @Test
    public void testShardedDataDistribution() {
        List<Document> pipeline = ((AggregationImpl<Document>) getDs().aggregate(aggregationOptions().collection("unused"))
                .pipeline(shardedDataDistribution())).pipeline();
        assertEquals(of(Document.parse("{ $shardedDataDistribution: { } }")), pipeline);

        checkMinServerVersion(ServerVersion.V6_0_3);
        withSharding(() -> {
            // with a local server, withSharding runs against that server, which may not be a mongos
            assumeTrue("isdbgrid".equals(getDatabase().runCommand(new Document("hello", 1)).getString("msg")),
                    "$shardedDataDistribution runs only on a mongos");
            String namespace = getDatabase().getName() + ".shardedDataDistribution";
            getDatabase().getCollection("shardedDataDistribution").insertOne(new Document("_id", 1).append("name", "Bob"));
            MongoDatabase admin = getDatabase("admin");
            admin.runCommand(new Document("shardCollection", namespace).append("key", new Document("_id", 1)));

            List<String> namespaces = admin.aggregate(pipeline).into(new ArrayList<>()).stream()
                    .map(distribution -> distribution.getString("ns"))
                    .toList();
            assertTrue(namespaces.contains(namespace), namespaces::toString);
        });
    }
}

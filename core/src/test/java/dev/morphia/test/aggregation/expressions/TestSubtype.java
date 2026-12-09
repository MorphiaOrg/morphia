package dev.morphia.test.aggregation.expressions;

import java.util.Base64;
import java.util.List;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.TypeExpressions.subtype;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@code $subtype} has no documented example the audits extract, so this test checks the stage Morphia emits and, on a
 * server that has the operator (8.3 or later), the subtypes it returns. The literal is the manual's
 * {@code BinData(0, "gf1UcxdHTJ2HQ/EGQrO7mQ==")}, whose subtype is {@code 0}.
 */
public class TestSubtype extends TestBase {
    @Test
    @DisplayName("Return the subtype of binary values")
    public void testSubtype() {
        byte[] bytes = Base64.getDecoder().decode("gf1UcxdHTJ2HQ/EGQrO7mQ==");
        getDatabase().getCollection("files").insertMany(List.of(
                new Document("_id", 1).append("data", new Binary((byte) 0, bytes)),
                new Document("_id", 2).append("data", new Binary((byte) 4, bytes)),
                new Document("_id", 3).append("data", null),
                new Document("_id", 4)));

        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection("files"))
                .pipeline(project()
                        .include("subtype", subtype("$data"))
                        .include("literal", subtype(new Binary((byte) 0, bytes))),
                        sort().ascending("_id"));

        // The pipeline holds the literal as a BsonBinary, which doesn't equal a Binary, so the stages are compared as JSON.
        assertEquals(List.of("""
                {"$project": {"subtype": {"$subtype": "$data"}, \
                "literal": {"$subtype": {"$binary": {"base64": "gf1UcxdHTJ2HQ/EGQrO7mQ==", "subType": "00"}}}}}""",
                "{\"$sort\": {\"_id\": 1}}"),
                ((AggregationImpl<Document>) aggregation).pipeline().stream().map(Document::toJson).toList());

        checkMinServerVersion(ServerVersion.V8_3);
        List<Document> results = aggregation.toList();
        assertEquals(0, results.get(0).get("subtype"));
        assertEquals(0, results.get(0).get("literal"));
        assertEquals(4, results.get(1).get("subtype"));
        assertNull(results.get(2).get("subtype"));
        assertNull(results.get(3).get("subtype"));
    }
}

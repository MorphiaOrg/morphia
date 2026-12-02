package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.Miscellaneous.toHashedIndexKey;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The manual's only {@code $toHashedIndexKey} example runs on {@code db.aggregate} with {@code $documents}, which the
 * audits can't turn into a scenario, so this test seeds the same document into a collection instead.
 */
public class TestToHashedIndexKey extends TestBase {
    @Test
    @DisplayName("Hash a string as a hashed index would")
    public void testHashAString() {
        getDatabase().getCollection("values").insertOne(new Document("_id", 1).append("val", "string to hash"));

        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection("values"))
                .pipeline(addFields().field("hashedVal", toHashedIndexKey("$val")));

        assertEquals(List.of(Document.parse("{$addFields: {hashedVal: {$toHashedIndexKey: '$val'}}}")),
                ((AggregationImpl<Document>) aggregation).pipeline());

        // The value the manual's page prints.
        assertEquals(List.of(new Document("_id", 1).append("val", "string to hash").append("hashedVal", 763543691661428748L)),
                aggregation.toList());
    }
}

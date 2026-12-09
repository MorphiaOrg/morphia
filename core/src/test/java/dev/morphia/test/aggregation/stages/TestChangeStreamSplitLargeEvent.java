package dev.morphia.test.aggregation.stages;

import java.util.ArrayList;
import java.util.List;

import com.mongodb.client.model.ChangeStreamPreAndPostImagesOptions;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.changestream.FullDocument;
import com.mongodb.client.model.changestream.FullDocumentBeforeChange;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.query.MorphiaCursor;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.stages.ChangeStream.changeStream;
import static dev.morphia.aggregation.stages.ChangeStreamSplitLargeEvent.changeStreamSplitLargeEvent;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestChangeStreamSplitLargeEvent extends TestBase {
    private static final String COLLECTION = "changeStreamSplitLargeEvent";
    private static final int TEN_MB = 10 * 1024 * 1024;

    @Test
    public void testChangeStreamSplitLargeEvent() {
        Aggregation<Document> aggregation = getDs().aggregate(aggregationOptions().collection(COLLECTION))
                .pipeline(changeStream()
                        .fullDocument(FullDocument.REQUIRED)
                        .fullDocumentBeforeChange(FullDocumentBeforeChange.REQUIRED),
                        changeStreamSplitLargeEvent());
        assertEquals(List.of(
                Document.parse("{ $changeStream: { fullDocument: 'required', fullDocumentBeforeChange: 'required' } }"),
                Document.parse("{ $changeStreamSplitLargeEvent: { } }")),
                ((AggregationImpl<Document>) aggregation).pipeline());

        checkMinServerVersion(ServerVersion.V7_0);
        checkForReplicaSet();
        getDatabase().createCollection(COLLECTION, new CreateCollectionOptions()
                .changeStreamPreAndPostImagesOptions(new ChangeStreamPreAndPostImagesOptions(true)));

        try (MorphiaCursor<Document> cursor = aggregation.iterator()) {
            var collection = getDatabase().getCollection(COLLECTION);
            collection.insertOne(new Document("_id", 1).append("value", "a".repeat(TEN_MB)));
            // the update event carries the new document, the old document and the update description: about 30 MB in all
            collection.updateOne(new Document("_id", 1), new Document("$set", new Document("value", "b".repeat(TEN_MB))));

            Document insert = cursor.next();
            assertEquals("insert", insert.getString("operationType"));
            assertNull(insert.get("splitEvent"));

            List<Document> fragments = new ArrayList<>();
            Document splitEvent;
            do {
                Document fragment = cursor.next();
                splitEvent = fragment.get("splitEvent", Document.class);
                assertNotNull(splitEvent, () -> "Expected the update event to be split but it was returned whole: "
                        + fragment.keySet());
                fragments.add(fragment);
            } while (splitEvent.getInteger("fragment") < splitEvent.getInteger("of"));

            assertEquals("update", fragments.get(0).getString("operationType"));
            assertTrue(fragments.size() > 1, () -> fragments.size() + " fragments");
            for (int i = 0; i < fragments.size(); i++) {
                assertEquals(new Document("fragment", i + 1).append("of", fragments.size()),
                        fragments.get(i).get("splitEvent", Document.class));
            }
        }
    }
}

package dev.morphia.test;

import java.util.List;
import java.util.Map;

import com.mongodb.MongoCommandException;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.query.Find;
import dev.morphia.query.Query;

import org.bson.Document;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.ComparisonExpressions.eq;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Out.out;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.gt;

/**
 * The options set on {@link Query} and {@link Aggregation} (#3284).
 */
public class TestDriverStyleOptions extends TestBase {
    private static final String COLLECTION = "driverStyle";

    private void seed() {
        getDatabase().getCollection(COLLECTION).insertMany(List.of(
                new Document("_id", 1).append("x", 1),
                new Document("_id", 2).append("x", 2),
                new Document("_id", 3).append("x", 3)));
    }

    @Test
    public void queryOptionsChainAfterTheFilter() {
        seed();
        List<Document> found = getDs().find(Document.class)
                .collection(COLLECTION)
                .disableValidation()
                .filter(gt("x", 1))
                .find().sort(dev.morphia.query.Sort.descending("x"))
                .limit(1)
                .projection().include("x")
                .toList();

        Assertions.assertEquals(List.of(new Document("_id", 3).append("x", 3)), found);
    }

    @Test
    public void collectionSetAfterTheFilterReachesWrites() {
        seed();
        Query<Document> query = getDs().find(Document.class).disableValidation().filter(gt("x", 1)).collection(COLLECTION);

        Assertions.assertEquals(2, query.count());
        Assertions.assertEquals(2, query.delete(new dev.morphia.DeleteOptions().multi(true)).getDeletedCount());
        Assertions.assertEquals(1, getDatabase().getCollection(COLLECTION).countDocuments());
    }

    @Test
    public void explainAppliesTheCursorOptions() {
        seed();
        Map<String, Object> explain = getDs().find(Document.class)
                .collection(COLLECTION)
                .disableValidation()
                .filter(gt("x", 1))
                .find().limit(1)
                .explain();

        // the server echoes the command it explained
        Document command = (Document) explain.get("command");
        Assertions.assertNotNull(command, explain.toString());
        Assertions.assertEquals(1, ((Number) command.get("limit")).intValue(), command.toJson());
    }

    @Test
    public void explainKeepsTheLoggedQuery() {
        seed();
        Find<Document> find = getDs().find(Document.class)
                .collection(COLLECTION)
                .disableValidation()
                .filter(gt("x", 1))
                .find().logQuery();
        find.toList();
        String logged = find.getLoggedQuery();
        find.explain();

        Assertions.assertEquals(logged, find.getLoggedQuery());
    }

    @Test
    public void aggregationHintsReplaceEachOther() {
        seed();
        getDatabase().getCollection(COLLECTION).createIndex(Indexes.ascending("x"), new IndexOptions().name("by_x"));

        // the later name replaces the document naming no index, so the server accepts it
        List<Document> found = getDs().aggregate(Document.class)
                .collection(COLLECTION)
                .hint(new Document("missing", 1))
                .hint("by_x")
                .pipeline(match(gt("x", 2)))
                .toList();
        Assertions.assertEquals(1, found.size());
    }

    @Test
    public void firstKeepsLet() {
        seed();
        Document first = getDs().find(Document.class)
                .collection(COLLECTION)
                .disableValidation()
                .filter(expr(eq("$x", "$$wanted")))
                .find().let(new Document("wanted", 2))
                .first();

        Assertions.assertNotNull(first);
        Assertions.assertEquals(2, first.getInteger("_id"));
    }

    @Test
    public void firstKeepsTimeoutMode() {
        seed();
        // the driver refuses a timeout mode without timeoutMS, so the error shows the mode reached it
        Assertions.assertThrows(IllegalArgumentException.class, () -> getDs().find(Document.class)
                .collection(COLLECTION)
                .find().timeoutMode(TimeoutMode.ITERATION)
                .first());
    }

    @Test
    public void aggregationTimeoutModeIsSent() {
        seed();
        Assertions.assertThrows(IllegalArgumentException.class, () -> getDs().aggregate(Document.class)
                .collection(COLLECTION)
                .timeoutMode(TimeoutMode.ITERATION)
                .pipeline(match(gt("x", 1)))
                .toList());
    }

    @Test
    public void aggregationHintNamesAnIndex() {
        seed();
        getDatabase().getCollection(COLLECTION).createIndex(Indexes.ascending("x"), new IndexOptions().name("by_x"));

        List<Document> found = getDs().aggregate(Document.class)
                .collection(COLLECTION)
                .hint("by_x")
                .pipeline(match(gt("x", 2)))
                .toList();
        Assertions.assertEquals(1, found.size());

        Assertions.assertThrows(MongoCommandException.class, () -> getDs().aggregate(Document.class)
                .collection(COLLECTION)
                .hint("no_such_index")
                .pipeline(match(gt("x", 2)))
                .toList());
    }

    @Test
    public void aggregationOptionsCantChangeAfterOut() {
        seed();
        Aggregation<Document> aggregation = getDs().aggregate(Document.class)
                .collection(COLLECTION)
                .pipeline(match(gt("x", 1)), out("driverStyleOut"));

        Assertions.assertThrows(IllegalStateException.class, () -> aggregation.allowDiskUse(true));
        Assertions.assertEquals(2, getDatabase().getCollection("driverStyleOut").countDocuments());
    }

    @Test
    public void unmappedAggregationNeedsACollection() {
        Assertions.assertThrows(IllegalStateException.class, () -> getDs().aggregate(Document.class)
                .pipeline(match(gt("x", 1)))
                .toList());
    }
}

package dev.morphia.test;

import java.util.List;
import java.util.Map;

import com.mongodb.MongoCommandException;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import dev.morphia.aggregation.AggregationOptions;
import dev.morphia.internal.DriverFeature;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Query;

import org.bson.Document;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.ComparisonExpressions.eq;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.gt;

/**
 * Options that reach the driver: {@code explain()} and {@code first()} keep the find options, and an aggregation sends its
 * timeout mode and names an index with {@code hint(String)}.
 */
public class TestOptionForwarding extends TestBase {
    private static final String COLLECTION = "optionForwarding";

    private void seed() {
        getDatabase().getCollection(COLLECTION).insertMany(List.of(
                new Document("_id", 1).append("x", 1),
                new Document("_id", 2).append("x", 2),
                new Document("_id", 3).append("x", 3)));
    }

    private Query<Document> find(FindOptions options) {
        return getDs().find(Document.class, options.collection(COLLECTION)).disableValidation();
    }

    private AggregationOptions aggregation() {
        return aggregationOptions().collection(COLLECTION);
    }

    @Test
    public void explainAppliesTheFindOptions() {
        seed();
        Map<String, Object> explain = find(new FindOptions().limit(1)).filter(gt("x", 1)).explain();

        // the server echoes the command it explained
        Document command = (Document) explain.get("command");
        Assertions.assertNotNull(command, explain.toString());
        Assertions.assertEquals(1, ((Number) command.get("limit")).intValue(), command.toJson());
    }

    @Test
    public void explainKeepsTheLoggedQuery() {
        seed();
        Query<Document> query = find(new FindOptions().logQuery()).filter(gt("x", 1));
        query.iterator().toList();
        String logged = loggedQuery(query);
        query.explain();

        Assertions.assertEquals(logged, query.getLoggedQuery());
    }

    @Test
    public void firstKeepsLet() {
        seed();
        Document first = find(new FindOptions().let(new Document("wanted", 2)))
                .filter(expr(eq("$x", "$$wanted")))
                .first();

        Assertions.assertNotNull(first);
        Assertions.assertEquals(2, first.getInteger("_id"));
    }

    @Test
    public void firstKeepsTimeoutMode() {
        checkMinDriverVersion(DriverFeature.TIMEOUT_MODE);
        seed();
        // the driver refuses a timeout mode without timeoutMS, so the error shows the mode reached it
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> find(new FindOptions().timeoutMode(TimeoutMode.ITERATION)).first());
    }

    @Test
    public void aggregationTimeoutModeIsSent() {
        checkMinDriverVersion(DriverFeature.TIMEOUT_MODE);
        seed();
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> getDs().aggregate(aggregation().timeoutMode(TimeoutMode.ITERATION))
                        .pipeline(match(gt("x", 1)))
                        .toList());
    }

    @Test
    public void aggregationHintNamesAnIndex() {
        seed();
        getDatabase().getCollection(COLLECTION).createIndex(Indexes.ascending("x"), new IndexOptions().name("by_x"));

        List<Document> found = getDs().aggregate(aggregation().hint("by_x"))
                .pipeline(match(gt("x", 2)))
                .toList();
        Assertions.assertEquals(1, found.size());

        Assertions.assertThrows(MongoCommandException.class, () -> getDs().aggregate(aggregation().hint("no_such_index"))
                .pipeline(match(gt("x", 2)))
                .toList());
    }

    @Test
    public void aggregationCommandOptionIsSent() {
        checkMinDriverVersion(DriverFeature.COMMAND_OPTION);
        seed();
        // the server rejects an unknown command field, so the error shows the field reached it
        MongoCommandException e = Assertions.assertThrows(MongoCommandException.class,
                () -> getDs().aggregate(aggregation().commandOption("morphiaUnknownField", 1))
                        .pipeline(match(gt("x", 1)))
                        .toList());
        Assertions.assertTrue(e.getMessage().contains("morphiaUnknownField"), e.getMessage());
    }

    @Test
    public void aggregationCommandOptionNeedsDriver517() {
        Assumptions.assumeFalse(DriverFeature.COMMAND_OPTION.supported());
        Assertions.assertThrows(UnsupportedOperationException.class, () -> aggregation().commandOption("anyField", 1));
    }

    @Test
    public void timeoutModeNeedsDriver52() {
        Assumptions.assumeFalse(DriverFeature.TIMEOUT_MODE.supported());
        // null keeps TimeoutMode, which older drivers lack, from loading before the check runs
        Assertions.assertThrows(UnsupportedOperationException.class, () -> new FindOptions().timeoutMode(null));
        Assertions.assertThrows(UnsupportedOperationException.class, () -> aggregation().timeoutMode(null));
    }

    @Test
    public void aggregationHintsReplaceEachOther() {
        seed();
        getDatabase().getCollection(COLLECTION).createIndex(Indexes.ascending("x"), new IndexOptions().name("by_x"));

        // the later name replaces the document naming no index, so the server accepts it
        List<Document> found = getDs().aggregate(aggregation().hint(new Document("missing", 1)).hint("by_x"))
                .pipeline(match(gt("x", 2)))
                .toList();
        Assertions.assertEquals(1, found.size());
    }
}

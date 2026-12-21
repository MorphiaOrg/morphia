package dev.morphia.test.query.updates;

import java.util.List;
import java.util.Map;

import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.test.TemplatedTestBase;
import dev.morphia.test.models.User;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.elemMatch;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.in;
import static dev.morphia.query.updates.UpdateOperators.pull;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestPull extends TemplatedTestBase {

    /**
     * test data: dev/morphia/test/query/updates/pull/removeAllItemsThatEqualASpecifiedValue
     */
    @Test
    @DisplayName("Remove All Items That Equal a Specified Value")
    public void testRemoveAllItemsThatEqualASpecifiedValue() {
        testUpdate((query) -> query.filter(), pull("fruits", in(List.of("apples", "oranges"))),
                pull("vegetables", "carrots"));
    }

    /**
     * test data: dev/morphia/test/query/updates/pull/removeAllItemsThatMatchASpecifiedPullCondition
     */
    @Test
    @DisplayName("Remove All Items That Match a Specified ``$pull`` Condition")
    public void testRemoveAllItemsThatMatchASpecifiedPullCondition() {
        testUpdate((query) -> query.filter(eq("_id", 1)), pull("votes", gte(6)));
    }

    /**
     * test data: dev/morphia/test/query/updates/pull/removeItemsFromAnArrayOfDocuments
     */
    @Test
    @DisplayName("Remove Items from an Array of Documents")
    public void testRemoveItemsFromAnArrayOfDocuments() {
        testUpdate((query) -> query.filter(), pull("results", eq("score", 8), eq("item", "B")));
    }

    /**
     * test data: dev/morphia/test/query/updates/pull/removeItemsUsingElemMatch
     */
    @Test
    @DisplayName("Remove Items Using $elemMatch")
    public void testRemoveItemsUsingElemMatch() {
        testUpdate((query) -> query.filter(), pull("results", elemMatch(eq("score", 8), eq("item", "B"))));
    }

    /**
     * test data: dev/morphia/test/query/updates/pull/removeDocumentsFromNestedArrays
     */
    @Test
    @DisplayName("Remove Documents from Nested Arrays")
    public void testRemoveDocumentsFromNestedArrays() {
        testUpdate((query) -> query.filter(), pull("results", elemMatch("answers", eq("q", 2), gte("a", 8))));
    }

    @Test
    public void testSameFieldClauses() {
        var collection = getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName());
        String elements = "{score: 1, tags: ['a']}, {score: 5, tags: ['a', 'b']}, {score: 9, tags: ['b']}";
        Map<UpdateOperator, String> pulls = Map.of(
                pull("results", gt("score", 5), gt("score", 1)), "{score: 1, tags: ['a']}, {score: 5, tags: ['a', 'b']}",
                pull("results", eq("tags", "a"), eq("tags", "b")), "{score: 1, tags: ['a']}, {score: 9, tags: ['b']}",
                pull("results", eq("score", 5), gt("score", 3)), "{score: 1, tags: ['a']}, {score: 9, tags: ['b']}");
        pulls.forEach((pull, remaining) -> {
            collection.drop();
            collection.insertOne(Document.parse("{results: [" + elements + "]}"));
            getDs().find(User.class).disableValidation().update(pull);
            assertEquals(Document.parse("{results: [" + remaining + "]}").get("results"), collection.find().first().get("results"));
        });
    }
}

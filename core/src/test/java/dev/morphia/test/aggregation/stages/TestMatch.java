package dev.morphia.test.aggregation.stages;

import java.util.List;

import dev.morphia.query.filters.Filter;
import dev.morphia.test.TemplatedTestBase;
import dev.morphia.test.models.User;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.sum;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.query.filters.Filters.and;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.gt;
import static dev.morphia.query.filters.Filters.gte;
import static dev.morphia.query.filters.Filters.lt;
import static dev.morphia.query.filters.Filters.or;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestMatch extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/stages/match/equalityMatch
     */
    @Test
    @DisplayName("Equality Match")
    public void testEqualityMatch() {
        testPipeline(aggregation -> aggregation.pipeline(match(eq("author", "dave"))));
    }

    /**
     * test data: dev/morphia/test/aggregation/stages/match/performACount
     *
     */
    @Test
    @DisplayName("Perform a Count")
    public void testPerformACount() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(or(and(gt("score", 70), lt("score", 90)), gte("views", 1000))),
                group(id(null)).field("count", sum(1))));
    }

    @Test
    public void testSameFieldFilters() {
        getDatabase().getCollection(getMapper().getEntityModel(User.class).collectionName()).insertMany(List.of(
                Document.parse("{_id: 1, tags: ['red'], age: 5}"),
                Document.parse("{_id: 2, tags: ['blue'], age: 60}"),
                Document.parse("{_id: 3, tags: ['red', 'blue'], age: 200}")));

        assertEquals(List.of(3), ids(eq("tags", "red"), eq("tags", "blue")));
        assertEquals(List.of(3), ids(gt("age", 100), gt("age", 50)));
        assertEquals(List.of(1), ids(eq("age", 5), gt("age", 3)));
    }

    private List<Integer> ids(Filter... filters) {
        return getDs().aggregate(User.class, Document.class).pipeline(match(filters)).toList().stream()
                .map(document -> document.getInteger("_id"))
                .sorted()
                .toList();
    }
}

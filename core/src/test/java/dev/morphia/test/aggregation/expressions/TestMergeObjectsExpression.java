package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.expressions.ObjectExpressions.mergeObjects;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.ReplaceWith.replaceWith;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestMergeObjectsExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/mergeObjectsExpression/mergeAMovieSRatings
     */
    @Test
    @DisplayName("Merge a Movie's Ratings")
    public void testMergeAMovieSRatings() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("genres", "Action"), eq("year", 2010), exists("imdb.rating"), exists("tomatoes.critic.rating")),
                sort().ascending("title"),
                limit(5),
                replaceWith(document("title", "$title").field("year", "$year")
                        .field("ratings", mergeObjects().add("$imdb").add("$tomatoes.critic")))));
    }
}

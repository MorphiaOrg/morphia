package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestMaxExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/maxExpression/findEachMovieSHighestRating
     */
    @Test
    @DisplayName("Find Each Movie's Highest Rating")
    public void testFindEachMovieSHighestRating() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("title", List.of("The Godfather", "Schindler's List", "The Dark Knight")), gt("imdb.rating", 0),
                        gt("tomatoes.viewer.rating", 0), gt("tomatoes.critic.rating", 0)),
                project().suppressId().include("title")
                        .include("highestRating", max("$imdb.rating", "$tomatoes.viewer.rating", "$tomatoes.critic.rating")),
                sort().ascending("title")));
    }
}

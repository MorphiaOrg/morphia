package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.MathExpressions.multiply;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestMinExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/minExpression/findEachMovieSLowestRatingAndFirstGenre
     */
    @Test
    @DisplayName("Find Each Movie's Lowest Rating and First Genre")
    public void testFindEachMovieSLowestRatingAndFirstGenre() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("title", List.of("The Godfather", "Inception", "The Dark Knight"))),
                project().suppressId().include("title").include("firstAlphabeticalGenre", min("$genres"))
                        .include("lowestRating", min(multiply("$imdb.rating", 10), "$metacritic")),
                sort().ascending("title")));
    }
}

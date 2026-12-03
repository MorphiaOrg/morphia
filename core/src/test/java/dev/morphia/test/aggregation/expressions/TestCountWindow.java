package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestCountWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/countWindow/countMoviesWithASimilarRating
     */
    @Test
    @DisplayName("Count Movies with a Similar Rating")
    public void testCountMoviesWithASimilarRating() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("genres", "Action"), eq("year", 2000), ne("imdb.rating", null)),
                setWindowFields().sortBy(ascending("imdb.rating"))
                        .output(output("moviesWithSimilarRating")
                                .operator(dev.morphia.aggregation.expressions.AccumulatorExpressions.count()).window().range(-0.5, 0.5)),
                project().suppressId().include("title").include("imdb.rating").include("moviesWithSimilarRating"),
                sort().descending("imdb.rating"),
                limit(10)));
    }
}

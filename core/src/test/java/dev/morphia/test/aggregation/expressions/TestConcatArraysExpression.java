package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.concatArrays;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestConcatArraysExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/concatArraysExpression/combineAMovieSGenresAndWriters
     */
    @Test
    @DisplayName("Combine a Movie's Genres and Writers")
    public void testCombineAMovieSGenresAndWriters() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("title", "The Godfather")),
                project().suppressId().include("title").include("combinedMovieInfo", concatArrays("$genres", "$writers"))));
    }
}

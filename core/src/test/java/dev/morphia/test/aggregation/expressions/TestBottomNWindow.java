package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.array;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Unwind.unwind;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.Sort.descending;
import static dev.morphia.query.filters.Filters.*;

public class TestBottomNWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/bottomNWindow/findTheThreeLowestRatedMoviesInAWindow
     */
    @Test
    @DisplayName("Find the Three Lowest Rated Movies in a Window")
    public void testFindTheThreeLowestRatedMoviesInAWindow() {
        testPipeline((aggregation) -> aggregation.pipeline(
                unwind("genres"),
                match(eq("genres", "Action"), eq("rated", "PG-13"), lte("imdb.rating", 5), in("year", List.of(2000, 2001, 2002))),
                setWindowFields().partitionBy("$year")
                        .output(output("lowestThreeMovies").operator(bottomN(3, array("$title", "$imdb.rating"), descending("imdb.rating"),
                                ascending("title"))).window().documents("unbounded", "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("lowestThreeMovies")));
    }
}

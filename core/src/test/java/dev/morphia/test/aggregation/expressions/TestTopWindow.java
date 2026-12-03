package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.descending;
import static dev.morphia.query.filters.Filters.*;

public class TestTopWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/topWindow/findTheHighestRatedMoviePerYearOverAWindow
     */
    @Test
    @DisplayName("Find the Highest-Rated Movie Per Year Over a Window")
    public void testFindTheHighestRatedMoviePerYearOverAWindow() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1980, 1981, 1982)), exists("imdb.rating"), ne("imdb.rating", null), eq("genres", "Family"),
                        eq("rated", "PG")),
                setWindowFields().partitionBy("$year")
                        .output(output("highestRatedInYear").operator(top(document("title", "$title").field("rating", "$imdb.rating"),
                                descending("imdb.rating"))).window().documents("unbounded", "unbounded")),
                project().suppressId().include("title").include("year").include("rating", "$imdb.rating").include("highestRatedInYear"),
                limit(10)));
    }
}

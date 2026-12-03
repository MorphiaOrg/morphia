package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.Sort.descending;
import static dev.morphia.query.filters.Filters.*;

public class TestTopNWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/topNWindow/findTheThreeHighestRatedMoviesInAWindow
     */
    @Test
    @DisplayName("Find the Three Highest Rated Movies in a Window")
    public void testFindTheThreeHighestRatedMoviesInAWindow() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1999, 2001)), gte("imdb.rating", 8.5)),
                setWindowFields().partitionBy("$year")
                        .output(output("topThreeRatedInYear").operator(topN(3, document("rating", "$imdb.rating").field("title", "$title"),
                                descending("imdb.rating"), ascending("title"))).window().documents("unbounded", "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("topThreeRatedInYear"),
                sort().ascending("year").descending("imdb.rating")));
    }
}

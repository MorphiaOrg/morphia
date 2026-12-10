package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.elementAt;
import static dev.morphia.aggregation.expressions.MathExpressions.percentile;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestPercentileWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/percentileWindow/findTheTopTenPercentOfRatingsInEachYear
     */
    @Test
    @DisplayName("Find the Top Ten Percent of Ratings in Each Year")
    public void testFindTheTopTenPercentOfRatingsInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(2002, 2003, 2004)), eq("genres", "Action"), gte("imdb.votes", 5000)),
                setWindowFields().partitionBy("$year")
                        .output(output("top10PctRatingForYear").operator(percentile("$imdb.rating", List.of(0.9))).window()
                                .documents("unbounded", "unbounded")),
                match(expr(dev.morphia.aggregation.expressions.ComparisonExpressions.gte("$imdb.rating",
                        elementAt("$top10PctRatingForYear", 0)))),
                project().suppressId().include("title").include("year").include("imdb_rating", "$imdb.rating")
                        .include("top10PctRatingForYear"),
                sort().ascending("year").descending("imdb_rating")));
    }
}

package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestMinNWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/minNWindow/findTheTwoLowestRatingsInEachYear
     */
    @Test
    @DisplayName("Find the Two Lowest Ratings in Each Year")
    public void testFindTheTwoLowestRatingsInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1999, 2001)), lte("imdb.rating", 3.8), gt("imdb.rating", 0)),
                setWindowFields().partitionBy("$year")
                        .output(output("lowestTwoRatingsInYear").operator(minN(2, "$imdb.rating")).window().documents("unbounded",
                                "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("lowestTwoRatingsInYear"),
                sort().ascending("year").ascending("imdb.rating")));
    }
}

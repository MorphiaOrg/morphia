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
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestMaxWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/maxWindow/findTheHighestRatingInEachYear
     */
    @Test
    @DisplayName("Find the Highest Rating in Each Year")
    public void testFindTheHighestRatingInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1999, 2000)), gte("imdb.rating", 8.5)),
                setWindowFields().partitionBy("$year").sortBy(ascending("imdb.rating"))
                        .output(output("highestRatingInYear").operator(max("$imdb.rating")).window().documents("unbounded", "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("highestRatingInYear"),
                sort().ascending("year").ascending("imdb.rating")));
    }
}

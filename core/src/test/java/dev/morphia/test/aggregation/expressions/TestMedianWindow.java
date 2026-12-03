package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.MathExpressions.median;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestMedianWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/medianWindow/computeTheMedianRatingOverNeighboringYears
     */
    @Test
    @DisplayName("Compute the Median Rating Over Neighboring Years")
    public void testComputeTheMedianRatingOverNeighboringYears() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(all("genres", List.of("Adventure", "Comedy", "Drama")), gte("year", 2000), lte("year", 2005)),
                setWindowFields().sortBy(ascending("year"))
                        .output(output("medianRatingByYear").operator(median("$imdb.rating")).window().range(-1, 1)),
                project().suppressId().include("title").include("year").include("genres").include("imdb.rating")
                        .include("medianRatingByYear"),
                sort().ascending("year").descending("imdb.rating"),
                limit(10)));
    }
}

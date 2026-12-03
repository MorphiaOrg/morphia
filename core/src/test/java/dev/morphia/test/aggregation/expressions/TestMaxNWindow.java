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
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.descending;
import static dev.morphia.query.filters.Filters.*;

public class TestMaxNWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/maxNWindow/findTheThreeHighestRatingsInEachYear
     */
    @Test
    @DisplayName("Find the Three Highest Ratings in Each Year")
    public void testFindTheThreeHighestRatingsInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1999, 2001)), gte("imdb.rating", 8.5)),
                setWindowFields().partitionBy("$year").sortBy(descending("imdb.rating"))
                        .output(output("topThreeRatedInYear").operator(maxN(3, array("$imdb.rating", "$title"))).window()
                                .documents("unbounded", "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("topThreeRatedInYear"),
                sort().ascending("year").descending("imdb.rating")));
    }
}

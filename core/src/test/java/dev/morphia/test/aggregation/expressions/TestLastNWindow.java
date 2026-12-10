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
import static dev.morphia.query.Sort.descending;
import static dev.morphia.query.filters.Filters.*;

public class TestLastNWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/lastNWindow/findTheThreeLowestRatedMoviesInEachYear
     */
    @Test
    @DisplayName("Find the Three Lowest-Rated Movies in Each Year")
    public void testFindTheThreeLowestRatedMoviesInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1979, 1985, 1992)), lte("imdb.rating", 4.5), gt("imdb.rating", 0)),
                setWindowFields().partitionBy("$year").sortBy(descending("imdb.rating"), ascending("title"))
                        .output(output("lowestRatedThreeMoviesInYear").operator(lastN(3, "$title")).window().documents("unbounded",
                                "unbounded")),
                project().suppressId().include("title").include("year").include("imdb.rating").include("lowestRatedThreeMoviesInYear"),
                sort().ascending("year").descending("imdb.rating").ascending("title")));
    }
}

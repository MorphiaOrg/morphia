package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.expressions.WindowExpressions.documentNumber;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestMinWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/minWindow/findTheLowestRatingInEachYear
     */
    @Test
    @DisplayName("Find the Lowest Rating in Each Year")
    public void testFindTheLowestRatingInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1999, 2000, 2001)), lte("imdb.rating", 3.5)),
                setWindowFields().partitionBy("$year").sortBy(ascending("title"))
                        .output(output("minimumRatingInYear").operator(min("$imdb.rating")).window().documents("unbounded", "unbounded"),
                                output("rankInYear").operator(documentNumber())),
                project().suppressId().include("title").include("year").include("imdb", document("rating", "$imdb.rating"))
                        .include("minimumRatingInYear").include("rankInYear"),
                sort().ascending("year").ascending("title")));
    }
}

package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.query.Type;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.WindowExpressions.documentNumber;
import static dev.morphia.aggregation.expressions.WindowExpressions.stdDevSamp;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestStdDevSampWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/stdDevSampWindow/computeTheSampleStandardDeviationOfRatingsSoFar
     */
    @Test
    @DisplayName("Compute the Sample Standard Deviation of Ratings So Far")
    public void testComputeTheSampleStandardDeviationOfRatingsSoFar() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("genres", "Musical"), in("year", List.of(2009, 2010)), type("imdb.rating", Type.DOUBLE)),
                setWindowFields().partitionBy("$year").sortBy(ascending("title"))
                        .output(output("stdDevSampRatingInYear").operator(stdDevSamp("$imdb.rating")).window().documents("unbounded",
                                "current"),
                                output("rankInYear").operator(documentNumber())),
                project().suppressId().include("title").include("year").include("imdb.rating").include("stdDevSampRatingInYear")
                        .include("rankInYear"),
                sort().ascending("year").ascending("title")));
    }
}

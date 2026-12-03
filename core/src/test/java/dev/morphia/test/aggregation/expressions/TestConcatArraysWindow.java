package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.ArrayExpressions.concatArrays;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.in;

public class TestConcatArraysWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/concatArraysWindow/concatenateTheGenresSeenSoFarInEachYear
     */
    @Test
    @DisplayName("Concatenate the Genres Seen So Far in Each Year")
    public void testConcatenateTheGenresSeenSoFarInEachYear() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("year", List.of(1914, 1915))),
                setWindowFields().partitionBy(document("year", "$year")).sortBy(ascending("title"))
                        .output(output("combinedGenres").operator(concatArrays("$genres")).window().documents("unbounded", "current")),
                project().suppressId().include("year").include("title").include("combinedGenres")));
    }
}

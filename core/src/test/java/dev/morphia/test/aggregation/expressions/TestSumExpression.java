package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestSumExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/sumExpression/totalEachMovieSAwardWinsAndNominations
     */
    @Test
    @DisplayName("Total Each Movie's Award Wins and Nominations")
    public void testTotalEachMovieSAwardWinsAndNominations() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("title", List.of("The Godfather", "Inception", "The Dark Knight"))),
                project().suppressId().include("title").include("totalAwards", sum("$awards.wins", "$awards.nominations")),
                sort().descending("totalAwards")));
    }
}

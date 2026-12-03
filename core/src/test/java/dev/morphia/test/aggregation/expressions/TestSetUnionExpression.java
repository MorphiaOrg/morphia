package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.SetExpressions.setUnion;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestSetUnionExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/setUnionExpression/combineAMovieSCastAndDirectors
     */
    @Test
    @DisplayName("Combine a Movie's Cast and Directors")
    public void testCombineAMovieSCastAndDirectors() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("title", List.of("Annie Hall", "Reservoir Dogs"))),
                project().suppressId().include("title").include("cast").include("directors")
                        .include("keyContributors", setUnion("$cast", "$directors")),
                sort().ascending("title")));
    }
}

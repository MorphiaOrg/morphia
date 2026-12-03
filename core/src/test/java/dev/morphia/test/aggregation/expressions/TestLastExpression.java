package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.filters.Filters.*;

public class TestLastExpression extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/lastExpression/findEachMovieSLastCastMember
     */
    @Test
    @DisplayName("Find Each Movie's Last Cast Member")
    public void testFindEachMovieSLastCastMember() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(in("title", List.of("The Godfather", "Spirited Away", "The Dark Knight"))),
                addFields().field("lastCast", last("$cast")),
                project().suppressId().include("title").include("cast").include("lastCast"),
                sort().ascending("title")));
    }
}

package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.size;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.*;

public class TestMinNArrayElement extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/minNArrayElement/findEachMovieSFirstTwoGenresAlphabetically
     */
    @Test
    @DisplayName("Find Each Movie's First Two Genres Alphabetically")
    public void testFindEachMovieSFirstTwoGenresAlphabetically() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(expr(dev.morphia.aggregation.expressions.ComparisonExpressions.gte(size("$genres"), 3))),
                addFields().field("firstAlphabeticalGenres", minN(2, "$genres")),
                project().suppressId().include("title").include("genres").include("firstAlphabeticalGenres"),
                limit(5)));
    }
}

package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.SetExpressions.setUnion;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.eq;

public class TestSetUnionWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/setUnionWindow/unionTheGenresOfADirectorSMoviesSoFar
     */
    @Test
    @DisplayName("Union the Genres of a Director's Movies So Far")
    public void testUnionTheGenresOfADirectorSMoviesSoFar() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("directors", "Christopher Nolan")),
                setWindowFields().sortBy(ascending("year"))
                        .output(output("genresSoFar").operator(setUnion("$genres")).window().documents("unbounded", "current")),
                project().suppressId().include("title").include("year").include("genres").include("genresSoFar")));
    }
}

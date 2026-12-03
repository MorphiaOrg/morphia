package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.size;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestPushWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/pushWindow/pushThePrimaryGenresSeenSoFar
     */
    @Test
    @DisplayName("Push the Primary Genres Seen So Far")
    public void testPushThePrimaryGenresSeenSoFar() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("year", 2002), exists("genres"), ne("genres", List.of())),
                addFields().field("primaryGenre", first("$genres")),
                setWindowFields().sortBy(ascending("title"))
                        .output(output("genresSeenSoFar").operator(push("$primaryGenre")).window().documents("unbounded", "current")),
                project().suppressId().include("genresSeenSoFar", "$genresSeenSoFar").include("year", "$year").include("title", "$title")
                        .include("genre", "$primaryGenre").include("totalGenreCount", size("$genresSeenSoFar")),
                limit(8)));
    }
}

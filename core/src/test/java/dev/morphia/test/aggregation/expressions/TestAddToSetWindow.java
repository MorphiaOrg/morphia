package dev.morphia.test.aggregation.expressions;

import java.util.List;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ArrayExpressions.size;
import static dev.morphia.aggregation.expressions.Expressions.document;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Limit.limit;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestAddToSetWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/addToSetWindow/collectTheGenresSeenSoFar
     */
    @Test
    @DisplayName("Collect the Genres Seen So Far")
    public void testCollectTheGenresSeenSoFar() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("year", 2002), exists("genres"), ne("genres", List.of())),
                group(id(document("year", "$year").field("title", "$title").field("genre", first("$genres")))),
                setWindowFields().sortBy(ascending("_id.title"))
                        .output(output("genresSeenSoFar").operator(addToSet("$_id.genre")).window().documents("unbounded", "current")),
                project().suppressId().include("year", "$_id.year").include("title", "$_id.title").include("genre", "$_id.genre")
                        .include("genresSeenSoFar").include("uniqueGenreCount", size("$genresSeenSoFar")),
                limit(8)));
    }
}

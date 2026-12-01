package dev.morphia.test.aggregation.expressions;

import java.util.List;
import java.util.function.Function;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.test.TemplatedTestBase;

import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static dev.morphia.aggregation.expressions.TypeExpressions.toObject;
import static dev.morphia.aggregation.stages.Projection.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestToObject extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/toObject/convertStringToObject
     * <p>
     * The scenario names no minimum server, but {@code $toObject} is new in 8.3: the emitted stage is checked here on
     * every server, and the scenario runs only on 8.3 or later.
     */
    @Test
    @DisplayName("Convert String to Object")
    public void testConvertStringToObject() {
        Function<Aggregation<Document>, Aggregation<Document>> pipeline = (aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("parsedConfig", toObject("$config")));

        assertEquals(List.of(Document.parse("{$project: {_id: 0, parsedConfig: {$toObject: '$config'}}}")),
                ((AggregationImpl<Document>) pipeline.apply(getDs().aggregate(aggregationOptions().collection("jsonStrings"))))
                        .pipeline());

        checkMinServerVersion("8.3.0");
        testPipeline(pipeline);
    }
}

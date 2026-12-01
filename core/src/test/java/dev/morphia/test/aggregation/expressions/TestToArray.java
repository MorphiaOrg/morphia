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
import static dev.morphia.aggregation.expressions.TypeExpressions.toArray;
import static dev.morphia.aggregation.stages.Projection.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The scenarios name no minimum server, but {@code $toArray} is new in 8.3: each test checks the emitted stage on every
 * server and runs the scenario only on 8.3 or later.
 */
public class TestToArray extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/toArray/convertBinDataToArray
     */
    @Test
    @DisplayName("Convert binData to Array")
    public void testConvertBinDataToArray() {
        Function<Aggregation<Document>, Aggregation<Document>> pipeline = (aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("original", "$v")
                        .include("asArray", toArray("$v")));

        assertEmitted(pipeline, "t", "{$project: {_id: 0, original: '$v', asArray: {$toArray: '$v'}}}");

        checkMinServerVersion("8.3.0");
        testPipeline(pipeline);
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/toArray/convertStringToArray
     */
    @Test
    @DisplayName("Convert String to Array")
    public void testConvertStringToArray() {
        Function<Aggregation<Document>, Aggregation<Document>> pipeline = (aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("numbers", toArray("[1, 2, 3]"))
                        .include("documents", toArray("[{\"a\": 1}, {\"b\": 2}]")));

        assertEmitted(pipeline, "jsonStrings",
                "{$project: {_id: 0, numbers: {$toArray: '[1, 2, 3]'}, documents: {$toArray: '[{\"a\": 1}, {\"b\": 2}]'}}}");

        checkMinServerVersion("8.3.0");
        testPipeline(pipeline);
    }

    private void assertEmitted(Function<Aggregation<Document>, Aggregation<Document>> pipeline, String collection,
            String stage) {
        assertEquals(List.of(Document.parse(stage)),
                ((AggregationImpl<Document>) pipeline.apply(getDs().aggregate(aggregationOptions().collection(collection))))
                        .pipeline());
    }
}

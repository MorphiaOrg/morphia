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
import static dev.morphia.aggregation.expressions.HashAlgorithm.SHA256;
import static dev.morphia.aggregation.expressions.Miscellaneous.hexHash;
import static dev.morphia.aggregation.stages.Projection.project;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class TestHexHash extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/hexHash/hashAFieldValue
     * <p>
     * The scenario names no minimum server, but {@code $hexHash} is new in 8.3: the emitted stage is checked here on
     * every server, and the scenario runs only on 8.3 or later.
     */
    @Test
    @DisplayName("Hash a Field Value")
    public void testHashAFieldValue() {
        Function<Aggregation<Document>, Aggregation<Document>> pipeline = (aggregation) -> aggregation
                .pipeline(project()
                        .include("filename")
                        .include("hexHash", hexHash("$filename", SHA256)));

        assertEquals(List.of(Document.parse("{$project: {filename: 1, hexHash: {$hexHash: {input: '$filename', algorithm: 'sha256'}}}}")),
                ((AggregationImpl<Document>) pipeline.apply(getDs().aggregate(aggregationOptions().collection("files"))))
                        .pipeline());

        checkMinServerVersion("8.3.0");
        testPipeline(pipeline);
    }
}

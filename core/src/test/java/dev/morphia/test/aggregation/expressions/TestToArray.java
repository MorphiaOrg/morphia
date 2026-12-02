package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.TypeExpressions.toArray;
import static dev.morphia.aggregation.stages.Projection.project;

/**
 * {@code $toArray} is new in 8.3: the scenarios' minimum server (a reviewed override, since the page names none) runs them
 * only there, and older servers check just the pipeline Morphia emits.
 */
public class TestToArray extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/toArray/convertBinDataToArray
     */
    @Test
    @DisplayName("Convert binData to Array")
    public void testConvertBinDataToArray() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("original", "$v")
                        .include("asArray", toArray("$v"))));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/toArray/convertStringToArray
     */
    @Test
    @DisplayName("Convert String to Array")
    public void testConvertStringToArray() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("numbers", toArray("[1, 2, 3]"))
                        .include("documents", toArray("[{\"a\": 1}, {\"b\": 2}]"))));
    }
}

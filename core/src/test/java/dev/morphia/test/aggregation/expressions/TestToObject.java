package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.TypeExpressions.toObject;
import static dev.morphia.aggregation.stages.Projection.project;

/**
 * {@code $toObject} is new in 8.3: the scenario's minimum server (a reviewed override, since the page names none) runs it
 * only there, and older servers check just the pipeline Morphia emits.
 */
public class TestToObject extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/toObject/convertStringToObject
     */
    @Test
    @DisplayName("Convert String to Object")
    public void testConvertStringToObject() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .suppressId()
                        .include("parsedConfig", toObject("$config"))));
    }
}

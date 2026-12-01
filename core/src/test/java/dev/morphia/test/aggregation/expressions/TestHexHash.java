package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.HashAlgorithm.SHA256;
import static dev.morphia.aggregation.expressions.Miscellaneous.hexHash;
import static dev.morphia.aggregation.stages.Projection.project;

/**
 * {@code $hexHash} is new in 8.3: the scenario's minimum server (a reviewed override, since the page names none) runs it
 * only there, and older servers check just the pipeline Morphia emits.
 */
public class TestHexHash extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/hexHash/hashAFieldValue
     */
    @Test
    @DisplayName("Hash a Field Value")
    public void testHashAFieldValue() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project()
                        .include("filename")
                        .include("hexHash", hexHash("$filename", SHA256))));
    }
}

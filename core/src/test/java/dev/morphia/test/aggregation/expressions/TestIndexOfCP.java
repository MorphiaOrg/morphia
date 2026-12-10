package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.StringExpressions.indexOfCP;
import static dev.morphia.aggregation.stages.Projection.project;

public class TestIndexOfCP extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/indexOfCP/findASubstringSCodePointIndex
     *
     */
    @Test
    @DisplayName("Find a Substring's Code Point Index")
    public void testFindASubstringSCodePointIndex() {
        testPipeline((aggregation) -> aggregation.pipeline(project().include("cpLocation", indexOfCP("$item", "foo"))));
    }
}

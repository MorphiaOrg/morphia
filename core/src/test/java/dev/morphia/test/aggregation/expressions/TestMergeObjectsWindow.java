package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.expressions.ObjectExpressions.mergeObjects;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.aggregation.stages.Sort.sort;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestMergeObjectsWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/mergeObjectsWindow/mergeEachProductSSpecificationsSoFar
     */
    @Test
    @DisplayName("Merge Each Product's Specifications So Far")
    public void testMergeEachProductSSpecificationsSoFar() {
        testPipeline((aggregation) -> aggregation.pipeline(
                setWindowFields().partitionBy("$product").sortBy(ascending("date"))
                        .output(output("cumulativeSpecs").operator(mergeObjects().add("$specs")).window().documents("unbounded",
                                "current")),
                sort().ascending("product").ascending("date"),
                project().suppressId().include("product").include("date").include("specs").include("cumulativeSpecs")));
    }
}

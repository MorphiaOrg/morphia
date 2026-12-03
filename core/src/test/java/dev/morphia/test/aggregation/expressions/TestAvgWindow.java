package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.*;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;
import static dev.morphia.query.filters.Filters.*;

public class TestAvgWindow extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/avgWindow/averageTheQuantitySoldSoFarInEachState
     */
    @Test
    @DisplayName("Average the Quantity Sold So Far in Each State")
    public void testAverageTheQuantitySoldSoFarInEachState() {
        testPipeline((aggregation) -> aggregation.pipeline(
                setWindowFields().partitionBy("$state").sortBy(ascending("orderDate"))
                        .output(output("averageQuantityForState").operator(avg("$quantity")).window().documents("unbounded", "current"))));
    }
}

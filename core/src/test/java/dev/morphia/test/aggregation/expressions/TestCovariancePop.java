package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.ServerVersion;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.DateExpressions.year;
import static dev.morphia.aggregation.expressions.WindowExpressions.covariancePop;
import static dev.morphia.aggregation.stages.SetWindowFields.Output.output;
import static dev.morphia.aggregation.stages.SetWindowFields.setWindowFields;
import static dev.morphia.query.Sort.ascending;

public class TestCovariancePop extends TemplatedTestBase {

    @BeforeEach
    public void versionCheck() {
        checkMinServerVersion(ServerVersion.V5_0);
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/covariancePop/covariancePopExpressionOperator
     * 
     */
    @Test
    @DisplayName("main")
    public void testCovariancePopExpressionOperator() {
        testPipeline((aggregation) -> aggregation
                .pipeline(setWindowFields().partitionBy("$state").sortBy(ascending("orderDate"))
                        .output(output("covariancePopForState").operator(covariancePop(year("$orderDate"), "$quantity"))
                                .window().documents("unbounded", "current"))));
    }

}

package dev.morphia.test.aggregation.expressions;

import dev.morphia.aggregation.expressions.TimeUnit;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.avg;
import static dev.morphia.aggregation.expressions.DateExpressions.dateDiff;
import static dev.morphia.aggregation.expressions.MathExpressions.trunc;
import static dev.morphia.aggregation.stages.Group.group;
import static dev.morphia.aggregation.stages.Group.id;
import static dev.morphia.aggregation.stages.Projection.project;
import static java.time.DayOfWeek.*;

public class TestDateDiff extends TemplatedTestBase {

    @BeforeEach
    public void versionCheck() {
        checkMinServerVersion(ServerVersion.V5_0);
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/dateDiff/elapsedTime
     * 
     */
    @Test
    @DisplayName("Elapsed Time")
    public void testElapsedTime() {
        testPipeline((aggregation) -> aggregation.pipeline(
                group(id(null)).field("averageTime", avg(dateDiff("$purchased", "$delivered", TimeUnit.DAY))),
                project().suppressId().include("numDays", trunc("$averageTime", 1))

        ));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/dateDiff/resultPrecision
     *
     */
    @Test
    @DisplayName("Result Precision")
    public void testResultPrecision() {
        testPipeline((aggregation) -> aggregation.pipeline(project()
                .include("Start", "$start")
                .include("End", "$end")
                .include("years", dateDiff("$start", "$end", TimeUnit.YEAR))
                .include("months", dateDiff("$start", "$end", TimeUnit.MONTH))
                .include("days", dateDiff("$start", "$end", TimeUnit.DAY))
                .suppressId()));
    }

}

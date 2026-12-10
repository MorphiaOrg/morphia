package dev.morphia.test.aggregation.expressions;

import java.time.Instant;
import java.util.Date;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.DateExpressions.dateToString;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.eq;

public class TestDateToString extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/dateToString/dateToStringExpressionOperator
     *
     */
    @Test
    @DisplayName("main")
    public void testDateToStringExpressionOperator() {
        testPipeline((aggregation) -> aggregation.pipeline(
                match(eq("date", Date.from(Instant.parse("1975-01-21T00:31:22Z")))),
                project()
                        .suppressId()
                        .include("yearMonthDayUTC", dateToString().date("$date").format("%Y-%m-%d"))
                        .include("timewithOffsetNY",
                                dateToString().date("$date").format("%H:%M:%S:%L%z").timeZone("America/New_York"))
                        .include("timewithOffset430", dateToString().date("$date").format("%H:%M:%S:%L%z").timeZone("+04:30"))
                        .include("minutesOffsetNY", dateToString().date("$date").format("%Z").timeZone("America/New_York"))
                        .include("minutesOffset430", dateToString().date("$date").format("%Z").timeZone("+04:30"))
                        .include("abbreviated_month", dateToString().date("$date").format("%b").timeZone("+04:30"))
                        .include("full_month", dateToString().date("$date").format("%B").timeZone("+04:30"))));
    }

}

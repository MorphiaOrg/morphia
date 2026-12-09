package dev.morphia.test.aggregation.expressions;

import dev.morphia.aggregation.expressions.TimeUnit;
import dev.morphia.test.ServerVersion;
import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.ComparisonExpressions.gt;
import static dev.morphia.aggregation.expressions.DateExpressions.dateAdd;
import static dev.morphia.aggregation.expressions.DateExpressions.dateToString;
import static dev.morphia.aggregation.stages.Match.match;
import static dev.morphia.aggregation.stages.Merge.merge;
import static dev.morphia.aggregation.stages.Projection.project;
import static dev.morphia.query.filters.Filters.expr;

public class TestDateAdd extends TemplatedTestBase {

    @BeforeEach
    public void versionCheck() {
        checkMinServerVersion(ServerVersion.V5_0);
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/dateAdd/addAFutureDate
     * 
     */
    @Test
    @DisplayName("Add a Future Date")
    public void testAddAFutureDate() {
        testPipeline(aggregation -> aggregation.pipeline(
                project().include("expectedDeliveryDate", dateAdd("$purchaseDate", 3, TimeUnit.DAY)),
                merge("shipping")));

    }

    @Test
    @DisplayName("Adjust for Daylight Savings Time")
    public void testAdjustForDaylightSavingsTime() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().suppressId().include("location").include("start", dateToString().format("%Y-%m-%d %H:%M").date("$login"))
                        .include("days",
                                dateToString().format("%Y-%m-%d %H:%M").date(dateAdd("$login", 1, TimeUnit.DAY).timezone("$location")))
                        .include("hours",
                                dateToString().format("%Y-%m-%d %H:%M").date(dateAdd("$login", 24, TimeUnit.HOUR).timezone("$location")))
                        .include("startTZInfo", dateToString().format("%Y-%m-%d %H:%M").date("$login").timeZone("$location"))
                        .include("daysTZInfo",
                                dateToString().format("%Y-%m-%d %H:%M").date(dateAdd("$login", 1, TimeUnit.DAY).timezone("$location"))
                                        .timeZone("$location"))
                        .include("hoursTZInfo", dateToString().format("%Y-%m-%d %H:%M")
                                .date(dateAdd("$login", 24, TimeUnit.HOUR).timezone("$location")).timeZone("$location"))));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/dateAdd/filterOnADateRange
     */
    @Test
    @DisplayName("Filter on a Date Range")
    public void testFilterOnADateRange() {
        testPipeline(aggregation -> aggregation.pipeline(
                match(expr(gt("$deliveryDate", dateAdd("$purchaseDate", 5, TimeUnit.DAY)))),
                project().suppressId().include("custId")
                        .include("purchased", dateToString().format("%Y-%m-%d").date("$purchaseDate"))
                        .include("delivery", dateToString().format("%Y-%m-%d").date("$deliveryDate"))));
    }
}

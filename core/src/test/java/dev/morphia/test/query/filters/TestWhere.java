package dev.morphia.test.query.filters;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.function;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.where;

public class TestWhere extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/query/filters/where/matchANameHashWithWhere
     */
    @Test
    @DisplayName("Match a Name Hash with $where")
    public void testMatchANameHashWithWhere() {
        testQuery((query) -> query.filter(where("""
                function() {
                   return (hex_md5(this.name) == "9b53e667f30cd329dca1ec9e6a83e994")
                }""")).find());
    }

    /**
     * test data: dev/morphia/test/query/filters/where/matchANameHashWithFunction
     */
    @Test
    @DisplayName("Match a Name Hash with $function")
    public void testMatchANameHashWithFunction() {
        testQuery((query) -> query.filter(expr(function(
                "function(name) { return hex_md5(name) == \"9b53e667f30cd329dca1ec9e6a83e994\"; }", "$name"))).find());
    }
}

package dev.morphia.test.aggregation.expressions;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.AccumulatorExpressions.function;
import static dev.morphia.aggregation.stages.AddFields.addFields;
import static dev.morphia.query.filters.Filters.expr;
import static dev.morphia.query.filters.Filters.where;

public class TestFunction extends TemplatedTestBase {

    @Test
    @DisplayName("Example 1: Usage Example")
    public void testExample1UsageExample() {
        // The function bodies are the page's text, indentation included.
        String isFound = """
                function(name) {
                                     return hex_md5(name) == "15b0a220baa16331e8d80e15367677ad"
                                  }""";
        String message = """
                function(name, scores) {
                                     let total = Array.sum(scores);
                                     return `Hello ${name}.  Your total score is ${total}.`
                                  }""";
        testPipeline((aggregation) -> aggregation.pipeline(
                addFields()
                        .field("isFound", function(isFound, "$name"))
                        .field("message", function(message, "$name", "$scores"))));
    }

    @Test
    @DisplayName("Find a Player by Name Hash with $where")
    public void testFindAPlayerByNameHashWithWhere() {
        String predicate = """
                function() {
                   return (hex_md5(this.name) == "15b0a220baa16331e8d80e15367677ad")
                }""";
        testQuery((query) -> query.filter(where(predicate)).find());
    }

    @Test
    @DisplayName("Find a Player by Name Hash with $function")
    public void testFindAPlayerByNameHashWithFunction() {
        String body = "function(name) { return hex_md5(name) == \"15b0a220baa16331e8d80e15367677ad\"; }";
        testQuery((query) -> query.filter(expr(function(body, "$name"))).find());
    }
}

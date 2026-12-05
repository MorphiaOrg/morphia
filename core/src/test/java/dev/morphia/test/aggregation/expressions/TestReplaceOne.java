package dev.morphia.test.aggregation.expressions;

import java.util.regex.Pattern;

import dev.morphia.test.TemplatedTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.morphia.aggregation.expressions.StringExpressions.replaceOne;
import static dev.morphia.aggregation.stages.Projection.project;

public class TestReplaceOne extends TemplatedTestBase {
    /**
     * test data: dev/morphia/test/aggregation/expressions/replaceOne/replaceOneExpressionOperator
     * 
     */
    @Test
    @DisplayName("main")
    public void testReplaceOneExpressionOperator() {
        testPipeline((aggregation) -> aggregation
                .pipeline(project().include("item", replaceOne("$item", "blue paint", "red paint"))));
    }

    /**
     * test data: dev/morphia/test/aggregation/expressions/replaceOne/replaceUsingRegex
     */
    @Test
    @DisplayName("Replace Using Regex")
    public void testReplaceUsingRegex() {
        testPipeline((aggregation) -> aggregation.pipeline(
                project().include("item", replaceOne("$item", Pattern.compile("\\bblue\\b"), "navy"))));
    }
}

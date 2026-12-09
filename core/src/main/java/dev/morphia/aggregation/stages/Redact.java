package dev.morphia.aggregation.stages;

import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.annotations.internal.MorphiaInternal;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Restricts the contents of the documents based on information stored in the documents themselves.
 *
 * @aggregation.stage $redact
 */
public class Redact extends Stage {
    private Expression expression;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected Redact() {
        super("$redact");
    }

    /**
     * Creates a redaction stage with the given expression
     *
     * @param expression the expression, or a value such as a system variable
     * @return the new field
     * @since 2.2
     * @aggregation.stage $redact
     */
    public static Redact redact(Object expression) {
        Redact redact = new Redact();
        redact.expression = wrap(expression);
        return redact;
    }

    /**
     * @return the expression
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression getExpression() {
        return expression;
    }
}

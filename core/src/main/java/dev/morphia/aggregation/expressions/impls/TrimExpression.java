package dev.morphia.aggregation.expressions.impls;

import dev.morphia.annotations.internal.MorphiaInternal;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Removes whitespace or the specified characters from a string.
 */
public class TrimExpression extends Expression {
    private final Expression input;
    private Expression chars;

    /**
     * @param operator the operator name
     * @param input    the input
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public TrimExpression(String operator, Expression input) {
        super(operator);
        this.input = input;
    }

    /**
     * @param chars the character(s) to trim from the input: a string, or any expression that resolves to a string, such
     *              as a field reference or a {@code $concat}
     * @return this
     */
    public TrimExpression chars(Object chars) {
        this.chars = wrap(chars);
        return this;
    }

    /**
     * @hidden
     * @morphia.internal
     * @return the input
     */
    @MorphiaInternal
    public Expression input() {
        return input;
    }

    /**
     * @hidden
     * @morphia.internal
     * @return the chars
     */
    @MorphiaInternal
    public Expression chars() {
        return chars;
    }
}

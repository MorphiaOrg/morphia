package dev.morphia.aggregation.expressions.impls;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class MinMaxScalerExpression extends Expression {
    private final Expression input;
    @Nullable
    private final Expression min;
    @Nullable
    private final Expression max;

    /**
     * @param input the value to normalize
     * @param min   the lower bound of the output range, or null for the server's default of 0
     * @param max   the upper bound of the output range, or null for the server's default of 1
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public MinMaxScalerExpression(Expression input, @Nullable Expression min, @Nullable Expression max) {
        super("$minMaxScaler");
        this.input = input;
        this.min = min;
        this.max = max;
    }

    /**
     * @return the value to normalize
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression input() {
        return input;
    }

    /**
     * @return the lower bound of the output range
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public Expression min() {
        return min;
    }

    /**
     * @return the upper bound of the output range
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public Expression max() {
        return max;
    }
}

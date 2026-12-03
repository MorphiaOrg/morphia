package dev.morphia.aggregation.expressions.impls;

import java.util.List;
import java.util.Set;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * The form an operator takes as an accumulator: a {@code $group} field or a {@code $setWindowFields} output. As accumulators,
 * {@code $concatArrays} and {@code $setUnion} take one array expression and read an array of it as an array of arrays, where as
 * expressions they take an array of the arrays to combine; their builders write the expression form.
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public final class AccumulatorForm {
    private static final Set<String> SINGLE_OPERAND = Set.of("$concatArrays", "$setUnion");

    private AccumulatorForm() {
    }

    /**
     * @param value the accumulator, as an expression builder wrote it
     * @return the accumulator as its position takes it: a single-operand {@code $concatArrays} or {@code $setUnion} writes its
     *         operand as itself, and anything else is unchanged
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public static Object of(@Nullable Object value) {
        if (value != null && value.getClass() == Expression.class) {
            Expression expression = (Expression) value;
            if (SINGLE_OPERAND.contains(expression.operation()) && expression.value() instanceof ExpressionList list) {
                List<Expression> operands = list.values();
                if (operands.size() == 1) {
                    return new Expression(expression.operation(), operands.get(0));
                }
            }
        }
        return value;
    }
}

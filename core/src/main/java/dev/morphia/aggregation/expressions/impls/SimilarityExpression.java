package dev.morphia.aggregation.expressions.impls;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Computes a similarity measure between two vectors: {@code $similarityCosine}, {@code $similarityDotProduct} or
 * {@code $similarityEuclidean}.
 *
 * @since 3.0
 */
public class SimilarityExpression extends Expression {
    private final Expression first;

    private final Expression second;

    @Nullable
    private Boolean score;

    /**
     * @param operator the operator name
     * @param first    the first vector
     * @param second   the second vector
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public SimilarityExpression(String operator, Expression first, Expression second) {
        super(operator);
        this.first = first;
        this.second = second;
    }

    /**
     * Sets whether the server normalizes the raw similarity to a score. The normalization depends on the operator, and
     * the factory method that created this expression describes it.
     *
     * @param score true to return the normalized score instead of the raw value
     * @return this
     */
    public SimilarityExpression score(boolean score) {
        this.score = score;
        return this;
    }

    /**
     * @return the first vector
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression first() {
        return first;
    }

    /**
     * @return the second vector
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression second() {
        return second;
    }

    /**
     * @return the score option, or null when it isn't set
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public Boolean score() {
        return score;
    }
}

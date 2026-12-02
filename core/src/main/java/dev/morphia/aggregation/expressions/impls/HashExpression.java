package dev.morphia.aggregation.expressions.impls;

import java.util.Objects;

import dev.morphia.aggregation.expressions.HashAlgorithm;
import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Hashes a string or binary value with a given algorithm.
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public class HashExpression extends Expression {
    private final Expression input;
    private final HashAlgorithm algorithm;

    /**
     * @param operation the operator name
     * @param input     the value to hash
     * @param algorithm the hash function
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public HashExpression(String operation, Expression input, HashAlgorithm algorithm) {
        super(operation);
        this.input = input;
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm");
    }

    /**
     * @return the value to hash
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression input() {
        return input;
    }

    /**
     * @return the hash function
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public HashAlgorithm algorithm() {
        return algorithm;
    }
}

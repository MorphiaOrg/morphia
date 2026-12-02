package dev.morphia.aggregation.expressions;

import dev.morphia.aggregation.expressions.impls.DocumentExpression;
import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.aggregation.expressions.impls.GetFieldExpression;
import dev.morphia.aggregation.expressions.impls.HashExpression;
import dev.morphia.aggregation.expressions.impls.SetFieldExpression;
import dev.morphia.aggregation.expressions.impls.UnsetFieldExpression;
import dev.morphia.aggregation.expressions.impls.ValueExpression;
import dev.morphia.query.filters.Filter;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Defines miscellaneous operators for aggregations.
 *
 * @since 2.2
 */
public final class Miscellaneous {
    private Miscellaneous() {
    }

    /**
     * Generates a new random ObjectId each time it is evaluated, for example to give documents in a view a unique
     * {@code _id}. To convert an existing value to an ObjectId, use {@link TypeExpressions#toObjectId(Object)}.
     *
     * @return the new expression
     * @aggregation.expression $createObjectId
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression createObjectId() {
        return new Expression("$createObjectId", new DocumentExpression());
    }

    /**
     * Returns the value of a specified field from a document. If you don't specify an object, $getField returns the value of the field
     * from $$CURRENT.
     *
     * @param field the field name
     * @return the new expression
     * @aggregation.expression $getField
     * @mongodb.server.release 5.0
     * @since 2.3
     */
    public static GetFieldExpression getField(String field) {
        return getField(new ValueExpression(field));
    }

    /**
     * Returns the value of a specified field from a document. If you don't specify an object, $getField returns the value of the field
     * from $$CURRENT.
     *
     * @param field the expression yielding the field name
     * @return the new expression
     * @aggregation.expression $getField
     * @mongodb.server.release 5.0
     * @since 2.3
     */
    public static GetFieldExpression getField(Object field) {
        return new GetFieldExpression(wrap(field));
    }

    /**
     * Hashes a string or binary value with the given algorithm and returns the digest as binary data. A null or missing
     * input yields null.
     *
     * @param input     the value to hash: any expression that resolves to a UTF-8 string or binary data
     * @param algorithm the hash function to apply
     * @return the new expression
     * @aggregation.expression $hash
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression hash(Object input, HashAlgorithm algorithm) {
        return new HashExpression("$hash", wrap(input), algorithm);
    }

    /**
     * Hashes a string or binary value with the given algorithm and returns the digest as an uppercase hexadecimal string.
     * A null or missing input yields null.
     *
     * @param input     the value to hash: any expression that resolves to a UTF-8 string or binary data
     * @param algorithm the hash function to apply
     * @return the new expression
     * @aggregation.expression $hexHash
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression hexHash(Object input, HashAlgorithm algorithm) {
        return new HashExpression("$hexHash", wrap(input), algorithm);
    }

    /**
     * Returns a random float between 0 and 1.
     *
     * @return the filter
     * @aggregation.expression $rand
     * @mongodb.server.release 4.4.2
     * @since 2.2
     */
    public static Expression rand() {
        return new Expression("$rand", new DocumentExpression());
    }

    /**
     * Matches a random selection of input documents. The number of documents selected approximates the sample rate expressed as a
     * percentage of the total number of documents.
     *
     * @param rate the rate to check against
     * @return the filter
     * @aggregation.expression $sampleRate
     * @mongodb.server.release 4.4.2
     * @since 2.2
     */
    public static Filter sampleRate(double rate) {
        return new SampleRateFilter(rate);
    }

    /**
     * Adds, updates, or removes a specified field in a document.
     *
     * @param field Field in the input object that you want to add, update, or remove. field can be any valid expression that resolves to
     *              a string constant.
     * @param input Document that contains the field that you want to add or update. input must resolve to an object, missing, null, or
     *              undefined.
     * @param value The value that you want to assign to field. value can be any valid expression. Set to $$REMOVE to remove field from
     *              the input document.
     * @return the new expression
     * @aggregation.expression $setField
     * @mongodb.server.release 5.0
     * @since 2.3
     */
    public static Expression setField(Object field, Object input, Object value) {
        return new SetFieldExpression(wrap(field), input, wrap(value));
    }

    /**
     * Computes the hash of a value with the hash function MongoDB uses for hashed indexes, returning it as a long. Unlike a
     * hashed index, it doesn't account for collation.
     *
     * @param value the value to hash: any expression
     * @return the new expression
     * @aggregation.expression $toHashedIndexKey
     * @mongodb.server.release 4.2
     * @since 3.0
     */
    public static Expression toHashedIndexKey(Object value) {
        return new Expression("$toHashedIndexKey", wrap(value));
    }

    /**
     * Removes a specified field in a document.
     *
     * @param field the expression yielding the field name
     * @param input Document that contains the field that you want to add or update. input must resolve to an object, missing, null, or
     *              undefined.
     * @return the new expression
     * @aggregation.expression $unsetField
     * @mongodb.server.release 5.0
     * @since 2.3
     */
    public static Expression unsetField(Object field, Object input) {
        return new UnsetFieldExpression(wrap(field), wrap(input));
    }

}

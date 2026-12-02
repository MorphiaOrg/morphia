package dev.morphia.aggregation.expressions;

import dev.morphia.aggregation.expressions.impls.ConvertExpression;
import dev.morphia.aggregation.expressions.impls.ConvertType;
import dev.morphia.aggregation.expressions.impls.Expression;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Defines helper methods for the type expressions
 *
 * @mongodb.driver.manual reference/operator/aggregation/#type-expression-operators Type Expressions
 * @since 2.0
 */
public final class TypeExpressions {
    private TypeExpressions() {
    }

    /**
     * Converts a value to a specified type.
     *
     * @param input the value to process
     * @param to    an expression giving the target type
     * @return the new expression
     * @aggregation.expression $convert
     */
    public static ConvertExpression convert(Object input, ConvertType to) {
        return new ConvertExpression(wrap(input), to);
    }

    /**
     * Checks if the specified expression resolves to one of the <a href="https://docs.mongodb.com/manual/reference/bson-types/#bson-types">
     * numeric BSON types.</a>
     *
     * @param input the value to check
     * @return the new expression
     * @aggregation.expression $isNumber
     * @mongodb.server.release 4.4
     * @since 2.1
     */
    public static Expression isNumber(Object input) {
        return new Expression("$isNumber", wrap(input));
    }

    /**
     * Returns the subtype of a value as an integer. Only binary data has a subtype; any other value is an error, and a null
     * or missing value yields null.
     *
     * @param input the value to check
     * @return the new expression
     * @aggregation.expression $subtype
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression subtype(Object input) {
        return new Expression("$subtype", wrap(input));
    }

    /**
     * Converts a value to an array. A string must hold a JSON array, and binary data must be a vector (subtype 9), which
     * converts to an array of booleans, integers or doubles. A null or missing value yields null; any other value is an
     * error. This is the shorthand for {@code $convert} with {@code to: "array"}.
     *
     * @param input the value to convert
     * @return the new expression
     * @aggregation.expression $toArray
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression toArray(Object input) {
        return new Expression("$toArray", wrap(input));
    }

    /**
     * Converts value to a boolean.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toBool
     */
    public static Expression toBool(Object input) {

        return new Expression("$toBool", wrap(input));
    }

    /**
     * Converts value to a Date.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toDate
     * @see DateExpressions#toDate(Object)
     */
    public static Expression toDate(Object input) {
        return DateExpressions.toDate(input);
    }

    /**
     * Converts value to a Decimal128.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toDecimal
     */
    public static Expression toDecimal(Object input) {
        return new Expression("$toDecimal", wrap(input));
    }

    /**
     * Converts value to a double.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toDouble
     */
    public static Expression toDouble(Object input) {
        return new Expression("$toDouble", wrap(input));
    }

    /**
     * Converts value to an integer.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toInt
     */
    public static Expression toInt(Object input) {
        return new Expression("$toInt", wrap(input));
    }

    /**
     * Converts value to a long.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toLong
     */
    public static Expression toLong(Object input) {
        return new Expression("$toLong", wrap(input));
    }

    /**
     * Converts a string holding a JSON object to a document. A null or missing value yields null; any other value, or a
     * string that isn't a JSON object, is an error. This is the shorthand for {@code $convert} with {@code to: "object"}.
     *
     * @param input the value to convert
     * @return the new expression
     * @aggregation.expression $toObject
     * @mongodb.server.release 8.3
     * @since 3.0
     */
    public static Expression toObject(Object input) {
        return new Expression("$toObject", wrap(input));
    }

    /**
     * Converts value to an ObjectId.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toObjectId
     */
    public static Expression toObjectId(Object input) {
        return new Expression("$toObjectId", wrap(input));
    }

    /**
     * Converts value to a string.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $toString
     */
    public static Expression toString(Object input) {
        return StringExpressions.toString(input);
    }

    /**
     * Converts a value to a UUID.
     *
     * @param input the value to convert
     * @return the new expression
     * @mongodb.server.release 8.0
     * @aggregation.expression $toUUID
     */
    public static Expression toUuid(Object input) {
        return new Expression("$toUUID", wrap(input));
    }

    /**
     * Return the BSON data type of the field.
     *
     * @param input the value to process
     * @return the new expression
     * @aggregation.expression $type
     */
    public static Expression type(Object input) {
        return new Expression("$type", wrap(input));
    }
}

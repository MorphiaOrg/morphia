package dev.morphia.aggregation.expressions;

import dev.morphia.aggregation.expressions.impls.Expression;

import static dev.morphia.aggregation.expressions.Expressions.document;

/**
 * Defines helper methods for the encrypted string expressions. These evaluate an argument against an encrypted field in a
 * collection with Queryable Encryption enabled, and return a boolean. They only work on encrypted fields whose encryption
 * schema enables the matching query type; for unencrypted fields, use the text search operators instead.
 *
 * @mongodb.driver.manual reference/mql/expressions/#encrypted-string-operators Encrypted String Expressions
 * @since 3.0
 */
public final class EncryptedStringExpressions {
    private EncryptedStringExpressions() {
    }

    /**
     * Returns true if a subset of characters in the encrypted string matches the given string. The field must have substring
     * queries enabled, and the length of the substring must be between the configured minimum and maximum, inclusive.
     *
     * @param input     the encrypted field to search, e.g. {@code "$lastName"}
     * @param substring the string to search for
     * @return the new expression
     * @aggregation.expression $encStrContains
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static Expression encStrContains(Object input, Object substring) {
        return new Expression("$encStrContains", document("input", input).field("substring", substring));
    }

    /**
     * Returns true if the last characters of the encrypted string match the given string. The field must have suffix queries enabled.
     *
     * @param input  the encrypted field to search, e.g. {@code "$lastName"}
     * @param suffix the string the field must end with
     * @return the new expression
     * @aggregation.expression $encStrEndsWith
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static Expression encStrEndsWith(Object input, Object suffix) {
        return new Expression("$encStrEndsWith", document("input", input).field("suffix", suffix));
    }

    /**
     * Returns true if the normalized form of the encrypted string equals the normalized form of the given string, so precomposed and
     * decomposed spellings of the same characters match. The field must have substring queries enabled; case and diacritic sensitivity come
     * from the field's text search index.
     *
     * @param input  the encrypted field to search, e.g. {@code "$lastName"}
     * @param string the string to compare with
     * @return the new expression
     * @aggregation.expression $encStrNormalizedEq
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static Expression encStrNormalizedEq(Object input, Object string) {
        return new Expression("$encStrNormalizedEq", document("input", input).field("string", string));
    }

    /**
     * Returns true if the first characters of the encrypted string match the given string. The field must have prefix queries enabled.
     *
     * @param input  the encrypted field to search, e.g. {@code "$lastName"}
     * @param prefix the string the field must start with
     * @return the new expression
     * @aggregation.expression $encStrStartsWith
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static Expression encStrStartsWith(Object input, Object prefix) {
        return new Expression("$encStrStartsWith", document("input", input).field("prefix", prefix));
    }
}

package dev.morphia.aggregation.expressions.impls;

import java.util.regex.Pattern;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.PatternCodec;

/**
 * Applies a regular expression (regex) to a string.
 */
public class RegexExpression extends Expression {
    private final Expression input;
    private String regex;
    private String options;
    private String flags = "";

    /**
     * @param operation the operation name
     * @param input     the input value
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public RegexExpression(String operation, Expression input) {
        super(operation);
        this.input = input;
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
     * @return the regex
     */
    @MorphiaInternal
    @Nullable
    public String regex() {
        return regex;
    }

    /**
     * @hidden
     * @morphia.internal
     * @return the options: those set explicitly plus the flags of a {@link Pattern} passed to {@link #pattern(Pattern)}
     */
    @MorphiaInternal
    @Nullable
    public String options() {
        if (options == null && flags.isEmpty()) {
            return null;
        }
        return (options == null ? flags : options + flags).chars().distinct()
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }

    /**
     * Optional options to apply to the regex. These are added to the flags of a {@link Pattern} passed to
     * {@link #pattern(Pattern)}.
     *
     * @param options the options: any of i, m, s, x and u, or null for none
     * @return this
     * @throws IllegalArgumentException if an option is not one MongoDB accepts
     */
    public RegexExpression options(@Nullable String options) {
        this.options = PatternCodec.regexOptions(options);
        return this;
    }

    /**
     * The regular expression
     *
     * @param pattern the regular expression
     * @return this
     */
    public RegexExpression pattern(String pattern) {
        this.regex = pattern;
        this.flags = "";
        return this;
    }

    /**
     * The regular expression. The pattern's flags (e.g. {@link Pattern#CASE_INSENSITIVE}) are sent as regex options, together with
     * any set via {@link #options(String)}.
     *
     * @param pattern the regular expression
     * @return this
     * @throws IllegalArgumentException if the pattern has a flag MongoDB has no regex option for, such as {@link Pattern#LITERAL}
     */
    public RegexExpression pattern(Pattern pattern) {
        this.regex = pattern.pattern();
        this.flags = PatternCodec.regexOptions(pattern);
        return this;
    }
}

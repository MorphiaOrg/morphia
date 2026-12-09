package dev.morphia.query.filters;

import java.util.regex.Pattern;

import com.mongodb.lang.Nullable;

import dev.morphia.Datastore;

import org.bson.BsonRegularExpression;
import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.aggregation.codecs.ExpressionHelper.regexOptions;
import static dev.morphia.aggregation.codecs.ExpressionHelper.value;

/**
 * Defines a regular expression filter
 *
 * @since 2.0
 */
@SuppressWarnings("unused")
public class RegexFilter extends Filter {
    private String options;
    @Nullable
    private Pattern pattern;

    RegexFilter(String field, @Nullable String pattern) {
        super("$regex", field, pattern);
    }

    RegexFilter(String field, Pattern pattern) {
        super("$regex", field, pattern.pattern());
        this.pattern = pattern;
    }

    @Override
    public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
        writer.writeStartDocument(path(datastore.getMapper()));
        if (isNot()) {
            writer.writeStartDocument("$not");
        }
        value(datastore, writer, "$regex", new BsonRegularExpression((String) getValue()), context);
        value(writer, "$options", regexOptions(options, pattern));
        if (isNot()) {
            writer.writeEndDocument();
        }
        writer.writeEndDocument();
    }

    /**
     * Optional options to apply to the regex
     *
     * @param options the options
     * @return this
     */
    public RegexFilter options(String options) {
        this.options = options;
        return this;
    }

    /**
     * The regular expression
     *
     * @param pattern the regular expression
     * @return this
     * @deprecated use {@link Filters#regex(String, String)}
     */
    @Deprecated(since = "2.4.0", forRemoval = true)
    public RegexFilter pattern(String pattern) {
        setValue(pattern);
        this.pattern = null;
        return this;
    }

    /**
     * The regular expression
     *
     * @param pattern the regular expression
     * @return this
     * @deprecated use {@link Filters#regex(String, Pattern)}
     */
    @Deprecated(since = "2.4.0", forRemoval = true)
    public RegexFilter pattern(Pattern pattern) {
        setValue(pattern.pattern());
        this.pattern = pattern;
        return this;
    }

    /**
     * Case insensitivity to match upper and lower cases.
     *
     * @return this
     */
    public RegexFilter caseInsensitive() {
        add("i");
        return this;
    }

    /**
     * “Extended” capability to ignore all white space characters in the $regex pattern unless escaped or included in a character class.
     * <p>
     * Additionally, it ignores characters in-between and including an un-escaped hash/pound (#) character and the next new line, so that
     * you may include comments in complicated patterns. This only applies to data characters; white space characters may never appear
     * within special character sequences in a pattern.
     * <p>
     * The x option does not affect the handling of the VT character (i.e. code 11).
     *
     * @return this
     */
    public RegexFilter extended() {
        add("x");
        return this;
    }

    /**
     * For patterns that include anchors (i.e. ^ for the start, $ for the end), match at the beginning or end of each line for strings
     * with multiline values. Without this option, these anchors match at beginning or end of the string.
     *
     * @return this
     */
    public RegexFilter multiline() {
        add("m");
        return this;
    }

    /**
     * Allows the dot character (i.e. {@code .}) to match all characters including newline characters.
     *
     * @return this
     */
    public RegexFilter special() {
        add("s");
        return this;
    }

    private void add(String option) {
        if (options == null) {
            options = "";
        }
        if (!options.contains(option)) {
            options += option;
        }
    }
}

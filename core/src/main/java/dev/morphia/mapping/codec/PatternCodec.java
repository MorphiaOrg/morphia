package dev.morphia.mapping.codec;

import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.mongodb.lang.Nullable;

import dev.morphia.sofia.Sofia;

import org.bson.BsonReader;
import org.bson.BsonRegularExpression;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;

/**
 * Morphia-local codec based on code from the Java Driver.
 * 
 * @hidden
 */
public class PatternCodec implements Codec<Pattern> {
    @Override
    public Pattern decode(BsonReader reader, DecoderContext decoderContext) {
        BsonRegularExpression regularExpression = reader.readRegularExpression();
        return Pattern.compile(regularExpression.getPattern(), getOptionsAsInt(regularExpression));
    }

    @Override
    public void encode(BsonWriter writer, Pattern value, EncoderContext encoderContext) {
        writer.writeString("/%s/%s".formatted(value.pattern(), getOptionsAsString(value.flags())));
    }

    @Override
    public Class<Pattern> getEncoderClass() {
        return Pattern.class;
    }

    /**
     * @param pattern the pattern
     * @return the flags passed to {@code Pattern.compile}, as the regex options MongoDB accepts
     * @throws IllegalArgumentException if the pattern was compiled with a flag MongoDB has no regex option for
     * @hidden
     */
    public static String regexOptions(Pattern pattern) {
        return regexOptions(compileFlags(pattern));
    }

    /**
     * @param flags the {@link Pattern} flags
     * @return the flags as the regex options MongoDB accepts
     * @throws IllegalArgumentException if a flag has no MongoDB regex option
     * @hidden
     */
    public static String regexOptions(int flags) {
        int unsupported = flags & ~SUPPORTED_FLAGS;
        StringJoiner names = new StringJoiner(", ");
        for (RegexFlag flag : RegexFlag.values()) {
            if ((unsupported & flag.javaFlag) != 0) {
                // GLOBAL shares its bit with Pattern.UNICODE_CHARACTER_CLASS
                names.add("Pattern." + (flag == RegexFlag.GLOBAL ? "UNICODE_CHARACTER_CLASS" : flag.name()));
            }
        }
        rejectUnsupported(names);
        return getOptionsAsString(flags);
    }

    /**
     * Pattern.flags() also reports flags written inside the regex, such as {@code a(?i)b}. Those stay in the regex text, where the
     * server keeps their scope, so only the flags passed to {@code Pattern.compile} are returned. A flag passed to
     * {@code Pattern.compile} that the regex also turns on inline (read without that flag) can't be told apart from the inline one
     * and is left out.
     *
     * @param pattern the pattern
     * @return the flags the pattern was compiled with
     * @hidden
     */
    public static int compileFlags(Pattern pattern) {
        int flags = pattern.flags();
        if ((flags & Pattern.LITERAL) == 0) {
            // A COMMENTS flag the bare regex doesn't turn on itself (as an inline (?x) would), or that the regex needs to parse, was
            // passed to compile: parse in that mode, so an inline flag inside a comment isn't mistaken for a real one.
            int context = flags & Pattern.COMMENTS;
            if (context != 0) {
                try {
                    context &= ~Pattern.compile(pattern.pattern()).flags();
                } catch (PatternSyntaxException e) {
                    // only parses in COMMENTS mode
                }
            }
            try {
                flags &= ~(Pattern.compile(pattern.pattern(), context).flags() & ~context);
            } catch (PatternSyntaxException e) {
                // the regex doesn't parse without its other flags: keep them all
            }
        }
        return flags;
    }

    /**
     * @param options the regex options, such as {@code "im"}
     * @return the options, unchanged
     * @throws IllegalArgumentException if an option is not one MongoDB accepts
     * @hidden
     */
    @Nullable
    public static String regexOptions(@Nullable String options) {
        if (options != null) {
            StringJoiner names = new StringJoiner(", ");
            options.chars().distinct().forEach(c -> {
                RegexFlag flag = RegexFlag.getByCharacter((char) c);
                if (flag == null || (flag.javaFlag & SUPPORTED_FLAGS) == 0) {
                    names.add("'" + (char) c + "'");
                }
            });
            rejectUnsupported(names);
        }
        return options;
    }

    private static void rejectUnsupported(StringJoiner names) {
        if (names.length() != 0) {
            throw new IllegalArgumentException(Sofia.unsupportedRegexFlags(names.toString()));
        }
    }

    private static String getOptionsAsString(final int patternFlags) {
        int flags = patternFlags;
        StringBuilder buf = new StringBuilder();

        for (final RegexFlag flag : RegexFlag.values()) {
            if ((patternFlags & flag.javaFlag) > 0) {
                buf.append(flag.flagChar);
                flags -= flag.javaFlag;
            }
        }

        if (flags > 0) {
            throw new IllegalArgumentException("some flags could not be recognized.");
        }

        return buf.toString();
    }

    private static int getOptionsAsInt(final BsonRegularExpression regularExpression) {
        int optionsInt = 0;

        String optionsString = regularExpression.getOptions();

        if (optionsString == null || optionsString.length() == 0) {
            return optionsInt;
        }

        optionsString = optionsString.toLowerCase();

        for (int i = 0; i < optionsString.length(); i++) {
            RegexFlag flag = RegexFlag.getByCharacter(optionsString.charAt(i));
            if (flag != null) {
                optionsInt |= flag.javaFlag;
                if (flag.unsupported != null) {
                    // TODO: deal with logging
                    // warnUnsupportedRegex( flag.unsupported );
                }
            } else {
                // TODO: throw a better exception here
                throw new IllegalArgumentException("unrecognized flag [" + optionsString.charAt(i) + "] " + (int) optionsString.charAt(i));
            }
        }
        return optionsInt;
    }

    private static final int GLOBAL_FLAG = 256;

    private static final int SUPPORTED_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL | Pattern.COMMENTS
            | Pattern.UNICODE_CASE;

    /**
     * @hidden
     */
    public enum RegexFlag {
        CANON_EQ(Pattern.CANON_EQ, 'c', "Pattern.CANON_EQ"),
        UNIX_LINES(Pattern.UNIX_LINES, 'd', "Pattern.UNIX_LINES"),
        GLOBAL(GLOBAL_FLAG, 'g', null),
        CASE_INSENSITIVE(Pattern.CASE_INSENSITIVE, 'i', null),
        MULTILINE(Pattern.MULTILINE, 'm', null),
        DOTALL(Pattern.DOTALL, 's', "Pattern.DOTALL"),
        LITERAL(Pattern.LITERAL, 't', "Pattern.LITERAL"),
        UNICODE_CASE(Pattern.UNICODE_CASE, 'u', "Pattern.UNICODE_CASE"),
        COMMENTS(Pattern.COMMENTS, 'x', null);

        private static final Map<Character, RegexFlag> BY_CHARACTER = new HashMap<>();

        public final int javaFlag;
        public final char flagChar;
        private final String unsupported;

        static {
            for (final RegexFlag flag : values()) {
                BY_CHARACTER.put(flag.flagChar, flag);
            }
        }

        public static RegexFlag getByCharacter(final char ch) {
            return BY_CHARACTER.get(ch);
        }

        RegexFlag(final int f, final char ch, @Nullable final String u) {
            javaFlag = f;
            flagChar = ch;
            unsupported = u;
        }
    }

}

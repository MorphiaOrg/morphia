package dev.morphia.aggregation.codecs;

import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.mongodb.MongoClientSettings;
import com.mongodb.client.model.Filters;
import com.mongodb.lang.Nullable;

import dev.morphia.Datastore;
import dev.morphia.aggregation.expressions.impls.ArrayLiteral;
import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.aggregation.expressions.impls.ExpressionList;
import dev.morphia.aggregation.expressions.impls.SingleValuedExpression;
import dev.morphia.aggregation.expressions.impls.ValueExpression;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.Sort;

import org.bson.BsonDocument;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

/**
 * @morphia.internal
 * @since 2.1
 */
@MorphiaInternal
public final class ExpressionHelper {
    private ExpressionHelper() {
    }

    public static void array(BsonWriter writer, Runnable body) {
        writer.writeStartArray();
        body.run();
        writer.writeEndArray();
    }

    public static void array(Datastore datastore, BsonWriter writer, String name, @Nullable List<Expression> list,
            EncoderContext encoderContext) {
        if (list != null) {
            array(writer, name, () -> {
                for (Expression expression : list) {
                    wrapExpression(datastore, writer, expression, encoderContext);
                }
            });
        }
    }

    public static void array(BsonWriter writer, String name, Runnable body) {
        writer.writeStartArray(name);
        body.run();
        writer.writeEndArray();
    }

    /**
     * @param datastore
     * @param writer
     * @param expression
     * @param encoderContext
     * @morphia.internal
     * @since 2.3
     */
    @MorphiaInternal
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static void wrapExpression(Datastore datastore, BsonWriter writer, @Nullable Expression expression,
            EncoderContext encoderContext) {
        if (expression != null) {
            if (expression instanceof SingleValuedExpression) {
                expression.encode(datastore, writer, encoderContext);
            } else {
                document(writer, () -> {
                    expression.encode(datastore, writer, encoderContext);
                });
            }
        }
    }

    public static void document(BsonWriter writer, Runnable body) {
        writer.writeStartDocument();
        body.run();
        writer.writeEndDocument();
    }

    public static void document(BsonWriter writer, String name, Runnable body) {
        writer.writeStartDocument(name);
        body.run();
        writer.writeEndDocument();
    }

    public static Document document(Mapper mapper, Document seed, Consumer<BsonWriter> body) {
        DocumentWriter writer = new DocumentWriter(mapper.getConfig(), seed);
        writer.writeStartDocument();
        body.accept(writer);
        writer.writeEndDocument();

        return writer.getDocument();
    }

    public static void encode(BsonWriter writer, Sort sort) {
        document(writer, () -> {
            writer.writeInt64(sort.getField(), sort.getOrder());
        });
    }

    /**
     * @param datastore
     * @param writer
     * @param name
     * @param expression
     * @param encoderContext
     * @morphia.internal
     */
    @MorphiaInternal
    public static void expression(Datastore datastore, BsonWriter writer, String name, @Nullable Expression expression,
            EncoderContext encoderContext) {
        if (expression != null) {
            writer.writeName(name);
            wrapExpression(datastore, writer, expression, encoderContext);
        }
    }

    /**
     * @param datastore
     * @param writer
     * @param expression
     * @param encoderContext
     * @morphia.internal
     */
    @MorphiaInternal
    public static void expression(Datastore datastore, BsonWriter writer, @Nullable Expression expression, EncoderContext encoderContext) {
        if (expression != null) {
            expression.encode(datastore, writer, encoderContext);
        }
    }

    /**
     * @param datastore
     * @param writer
     * @param name
     * @param value
     * @param encoderContext
     * @morphia.internal
     */
    @MorphiaInternal
    public static void value(Datastore datastore, BsonWriter writer, String name, @Nullable Object value, EncoderContext encoderContext) {
        if (value != null) {
            if (value instanceof List) {
                List<Object> list = (List<Object>) value;
                array(writer, name, () -> {
                    for (Object object : list) {
                        if (object != null) {
                            Codec codec = datastore.getCodecRegistry().get(object.getClass());
                            encoderContext.encodeWithChildContext(codec, writer, object);
                        } else {
                            writer.writeNull();
                        }
                    }
                });
            } else {
                writer.writeName(name);
                Codec codec = datastore.getCodecRegistry().get(value.getClass());
                encoderContext.encodeWithChildContext(codec, writer, value);
            }
        }
    }

    /**
     * Combines explicit regex options with the flags of a {@link Pattern}, without duplicates. Only the flags MongoDB has a regex
     * option for are sent (i, m, s, x and u); any other flag is ignored. Flags set inline in the regex, such as {@code a(?i)b}, stay
     * there and are not promoted to options. A flag passed to {@code Pattern.compile} that the regex also turns on inline (read
     * without that flag) can't be told apart from the inline one and is left out.
     *
     * @param options the explicit options, if any
     * @param pattern the pattern whose flags to add, if any
     * @return the combined options
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public static String regexOptions(@Nullable String options, @Nullable Pattern pattern) {
        if (pattern == null) {
            return options;
        }
        int explicit = pattern.flags();
        if ((explicit & Pattern.LITERAL) == 0) {
            // Pattern.flags() also reports inline flags such as a(?i)b: they stay in the regex, where the server keeps their scope.
            // A COMMENTS flag the bare regex doesn't turn on itself (as an inline (?x) would), or that the regex needs to parse, was
            // passed to compile: parse in that mode, so an inline flag inside a comment isn't mistaken for a real one.
            int context = explicit & Pattern.COMMENTS;
            if (context != 0) {
                try {
                    context &= ~Pattern.compile(pattern.pattern()).flags();
                } catch (PatternSyntaxException e) {
                    // only parses in COMMENTS mode
                }
            }
            try {
                explicit &= ~(Pattern.compile(pattern.pattern(), context).flags() & ~context);
            } catch (PatternSyntaxException e) {
                // the regex doesn't parse without its other flags: send them all
            }
        }
        // the driver's flag mapping; it also emits c, d, g and t, which MongoDB has no regex option for
        String flags = Filters.regex("r", Pattern.compile("", explicit))
                .toBsonDocument(BsonDocument.class, MongoClientSettings.getDefaultCodecRegistry())
                .getRegularExpression("r")
                .getOptions()
                .replaceAll("[^imsxu]", "");
        if (flags.isEmpty()) {
            return options;
        }
        return (options == null ? flags : options + flags).chars().distinct()
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }

    public static void value(BsonWriter writer, String name, @Nullable Boolean value) {
        if (value != null) {
            writer.writeBoolean(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable Integer value) {
        if (value != null) {
            writer.writeInt32(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable Double value) {
        if (value != null) {
            writer.writeDouble(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable Long value) {
        if (value != null) {
            writer.writeInt64(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable String value) {
        if (value != null) {
            writer.writeString(name, value);
        }
    }

    /**
     * @param datastore
     * @param writer
     * @param value
     * @param encoderContext
     * @morphia.internal
     */
    @MorphiaInternal
    public static void value(Datastore datastore, BsonWriter writer, @Nullable Object value, EncoderContext encoderContext) {
        if (value != null) {
            if (value instanceof Expression) {
                ((Expression) value).encode(datastore, writer, encoderContext);
            } else {
                Codec codec = datastore.getCodecRegistry().get(value.getClass());
                encoderContext.encodeWithChildContext(codec, writer, value);
            }
        }
    }

    /**
     * @param datastore
     * @param writer
     * @param name
     * @param expression
     * @param encoderContext
     * @morphia.internal
     * @since 2.3
     */
    @MorphiaInternal
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static void wrapExpression(Datastore datastore, BsonWriter writer, String name, @Nullable Expression expression,
            EncoderContext encoderContext) {
        if (expression != null) {
            writer.writeName(name);
            if (expression instanceof ValueExpression || expression instanceof ArrayLiteral || expression instanceof ExpressionList) {
                expression.encode(datastore, writer, encoderContext);
            } else {
                wrapExpression(datastore, writer, expression, encoderContext);
            }
        }
    }
}

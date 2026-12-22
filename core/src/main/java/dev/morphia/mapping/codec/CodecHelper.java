package dev.morphia.mapping.codec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.aggregation.expressions.impls.SimpleExpression;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonDocument;
import org.bson.BsonDocumentWriter;
import org.bson.BsonValue;
import org.bson.BsonWriter;
import org.bson.codecs.BsonValueCodec;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;

import static java.util.Arrays.asList;

public class CodecHelper {
    private static final BsonValueCodec BSON_VALUES = new BsonValueCodec();

    public static void array(BsonWriter writer, String name, Runnable body) {
        writer.writeStartArray(name);
        body.run();
        writer.writeEndArray();
    }

    public static void array(BsonWriter writer, Runnable body) {
        writer.writeStartArray();
        body.run();
        writer.writeEndArray();
    }

    public static void array(CodecRegistry codecRegistry, BsonWriter writer, String name, @Nullable List<Expression> list,
            EncoderContext encoderContext) {
        if (list != null) {
            array(writer, name, () -> {
                for (Expression expression : list) {
                    encodeIfNotNull(codecRegistry, writer, expression, encoderContext);
                }
            });
        }
    }

    @NonNull
    public static <T> List<T> coalesce(T first, T[] updates) {
        List<T> operators = new ArrayList<>();
        operators.add(first);
        operators.addAll(asList(updates));
        return operators;
    }

    public static void document(BsonWriter writer, String name, Runnable body) {
        writer.writeStartDocument(name);
        body.run();
        writer.writeEndDocument();
    }

    public static void document(BsonWriter writer, Runnable body) {
        writer.writeStartDocument();
        body.run();
        writer.writeEndDocument();
    }

    @MorphiaInternal
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static boolean encodeIfNotNull(CodecRegistry registry,
            BsonWriter writer,
            @Nullable Expression expression,
            EncoderContext encoderContext) {
        if (expression != null) {
            Codec codec = registry.get(expression.getClass());
            if (expression instanceof SimpleExpression) {
                codec.encode(writer, expression, encoderContext);
            } else {
                document(writer, () -> {
                    codec.encode(writer, expression, encoderContext);
                });
            }
            return true;
        }
        return false;
    }

    @MorphiaInternal
    public static boolean encodeIfNotNull(CodecRegistry registry, BsonWriter writer, String name, @Nullable Expression expression,
            EncoderContext encoderContext) {
        if (expression != null) {
            writer.writeName(name);
            encodeIfNotNull(registry, writer, expression, encoderContext);
            return true;
        }
        return false;
    }

    public static void value(BsonWriter writer, String name, @Nullable Boolean value) {
        if (value != null) {
            writer.writeBoolean(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable Double value) {
        if (value != null) {
            writer.writeDouble(name, value);
        }
    }

    public static void value(BsonWriter writer, String name, @Nullable Integer value) {
        if (value != null) {
            writer.writeInt32(name, value);
        }
    }

    /**
     * Writes a whole number as an Int32 when it fits, as the documentation and the shell write small whole numbers, and as an
     * Int64 otherwise. The server reads either the same way.
     *
     * @param writer the writer
     * @param value  the value
     * @morphia.internal
     */
    @MorphiaInternal
    public static void whole(BsonWriter writer, long value) {
        if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
            writer.writeInt32((int) value);
        } else {
            writer.writeInt64(value);
        }
    }

    /**
     * Writes a named whole number as {@link #whole(BsonWriter, long)} does.
     *
     * @param writer the writer
     * @param name   the field name
     * @param value  the value
     * @morphia.internal
     */
    @MorphiaInternal
    public static void whole(BsonWriter writer, String name, long value) {
        writer.writeName(name);
        whole(writer, value);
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

    public static void value(BsonWriter writer, String name, @Nullable Enum<?> value) {
        if (value != null) {
            writer.writeString(name, value.name().toLowerCase(Locale.ROOT));
        }
    }

    @MorphiaInternal
    public static void value(CodecRegistry codecRegistry, BsonWriter writer, String name, @Nullable Object value,
            EncoderContext encoderContext) {
        if (value != null) {
            writer.writeName(name);
            Codec codec = codecRegistry.get(value.getClass());
            encoderContext.encodeWithChildContext(codec, writer, value);
        }
    }

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public static void namedValue(BsonWriter writer, MorphiaDatastore datastore, @Nullable String name, @Nullable Object value,
            EncoderContext encoderContext) {
        writer.writeName(name);
        if (value != null) {
            Codec codec = datastore.getCodecRegistry().get(value.getClass());
            encoderContext.encodeWithChildContext(codec, writer, value);
        } else {
            writer.writeNull();
        }
    }

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public static void unnamedValue(BsonWriter writer, MorphiaDatastore datastore, @Nullable Object value,
            EncoderContext encoderContext) {
        if (value != null) {
            Codec codec = datastore.getCodecRegistry().get(value.getClass());
            encoderContext.encodeWithChildContext(codec, writer, value);
        } else {
            writer.writeNull();
        }
    }

    /**
     * Encodes a value once, so it can be inspected and then written as BSON without the registry's codecs applying twice.
     *
     * @param datastore      the datastore
     * @param value          the value
     * @param encoderContext the context
     * @return the encoded value
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public static BsonValue encoded(MorphiaDatastore datastore, @Nullable Object value, EncoderContext encoderContext) {
        BsonDocument encoded = new BsonDocument();
        BsonDocumentWriter values = new BsonDocumentWriter(encoded);
        document(values, () -> namedValue(values, datastore, "value", value, encoderContext));
        return encoded.get("value");
    }

    /**
     * @param writer         the writer
     * @param value          a value from {@link #encoded(MorphiaDatastore, Object, EncoderContext)}
     * @param encoderContext the context
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public static void bsonValue(BsonWriter writer, BsonValue value, EncoderContext encoderContext) {
        BSON_VALUES.encode(writer, value, encoderContext);
    }
}

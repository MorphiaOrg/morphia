package dev.morphia.query.filters;

import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.PathTarget;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.pojo.PropertyHandler;
import dev.morphia.mapping.codec.pojo.PropertyModel;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

import static java.lang.String.format;

/**
 * Base class for query filters
 *
 * @since 2.0
 */
@SuppressWarnings({ "unchecked", "rawtypes" })
public class Filter {
    private final String name;
    @Nullable
    private String field;
    /** The value as given; {@link #value} holds it encoded for the bound entity once {@link #getValue(MorphiaDatastore)} runs. */
    @Nullable
    private Object given;
    @Nullable
    private Object value;
    private boolean not;
    private boolean validate;
    private Class<?> entityClass;
    @Nullable
    private PathTarget pathTarget;
    private boolean mapped;

    /**
     * @param name the name of the filter
     */
    protected Filter(String name) {
        this.name = name;
    }

    /**
     * @param name  the name of the filter
     * @param field the field
     * @param value the value
     */
    protected Filter(String name, @Nullable String field, @Nullable Object value) {
        this.name = name;
        this.field = field != null ? field : "";
        this.given = value;
        this.value = value;
    }

    /**
     * @return true if this filter has been notted
     * @hidden
     * @morphia.internal
     * @see #not()
     */
    @MorphiaInternal
    public boolean isNot() {
        return not;
    }

    /**
     * Sets the query entity type on the filter
     *
     * @param type the type
     * @return this
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Filter entityType(Class<?> type) {
        if (type != entityClass) {
            // a filter reused with another entity maps its field and value again, for that entity
            unmap();
        }
        this.entityClass = type;
        return this;
    }

    /**
     * @return the filter field
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String getField() {
        return field;
    }

    /**
     * Negates this filter by wrapping in "$not: {}"
     *
     * @return this
     * @query.filter $not
     */
    public Filter not() {
        this.not = true;
        return this;
    }

    /**
     * @return the filter name
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String getName() {
        return name;
    }

    /**
     * @return the filter value
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Object getValue() {
        return value;
    }

    /**
     * @param value the value
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected void setValue(Object value) {
        this.given = value;
        this.value = value;
        mapped = false;
    }

    /**
     * Sets whether to validate field names or not
     *
     * @param validate true to validate
     * @return this
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Filter isValidating(boolean validate) {
        this.validate = validate;
        unmap();
        return this;
    }

    /**
     * Drops the cached field mapping and encoded value, so the next encoding maps them again from the field and value as given.
     */
    private void unmap() {
        pathTarget = null;
        mapped = false;
        value = given;
    }

    /**
     * @param datastore the datastore
     * @hidden
     * @morphia.internal
     * @return the value
     */
    @MorphiaInternal
    @Nullable
    public Object getValue(MorphiaDatastore datastore) {
        if (!mapped) {
            PropertyModel property = pathTarget(datastore.getMapper()).target();
            // encode directly: the property may be stored under a different name than the field this filter names
            if (property != null && datastore.getPropertyCodec(property) instanceof PropertyHandler handler) {
                this.value = handler.encode(given);
            }
            mapped = true;
        }
        return value;
    }

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Override
    public String toString() {
        return format("%s %s %s", field, name, value);
    }

    /**
     * @param mapper the mapper
     * @hidden
     * @morphia.internal
     * @return the path to use
     */
    @MorphiaInternal
    public String path(Mapper mapper) {
        return pathTarget(mapper).translatedPath();
    }

    private PathTarget pathTarget(Mapper mapper) {
        if (pathTarget == null) {
            pathTarget = new PathTarget(mapper, entityClass, field, validate);
        }

        return pathTarget;
    }

    /**
     * @param value          the value to write
     * @param datastore      the datastore
     * @param writer         the writer
     * @param encoderContext the encoder context
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected void writeValue(@Nullable Object value, MorphiaDatastore datastore, BsonWriter writer, EncoderContext encoderContext) {
        if (value != null) {
            Codec codec = datastore.getCodecRegistry().get(value.getClass());
            encoderContext.encodeWithChildContext(codec, writer, value);
        } else {
            writer.writeNull();
        }
    }
}

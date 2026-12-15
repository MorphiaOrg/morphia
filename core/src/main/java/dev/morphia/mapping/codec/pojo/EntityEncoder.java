package dev.morphia.mapping.codec.pojo;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.IdGenerator;
import org.bson.codecs.ObjectIdGenerator;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @param <T> the entity type
 * @hidden
 * @morphia.internal
 * @since 2.0
 */
@MorphiaInternal
public class EntityEncoder<T> implements org.bson.codecs.Encoder<T> {
    /**
     * The codecs this encoder has handed subtypes to, so later values of the same class skip the mapper lookups in
     * {@link #encodesDirectly}. Only for this class and {@link LifecycleEncoder}, whose decision depends on the class
     * alone; null for a subclass that may decide otherwise.
     */
    @Nullable
    private final Map<Class<?>, Codec<?>> handoffs;
    private static final Logger LOG = LoggerFactory.getLogger(EntityEncoder.class);

    public static final ObjectIdGenerator OBJECT_ID_GENERATOR = new ObjectIdGenerator();
    private final MorphiaCodec<T> morphiaCodec;
    private IdGenerator idGenerator;

    protected EntityEncoder(MorphiaCodec<T> morphiaCodec) {
        handoffs = getClass() == EntityEncoder.class || getClass() == LifecycleEncoder.class ? new ConcurrentHashMap<>() : null;
        this.morphiaCodec = morphiaCodec;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void encode(BsonWriter writer, T value, EncoderContext encoderContext) {
        EntityModel model = morphiaCodec.getEntityModel();
        Class type = value.getClass();
        Codec subtype = handoffs == null || type == model.getType() ? null : handoffs.get(type);
        if (subtype == null && encodesDirectly(value, model)) {
            LOG.debug("Encoding document using codec for {}", morphiaCodec.getEntityModel().getType().getName());

            // written out rather than through CodecHelper.document, whose lambda would capture these locals per encode
            writer.writeStartDocument();
            encodeIdProperty(writer, value, encoderContext, model.getIdProperty());
            if (model.useDiscriminator()) {
                encodeDiscriminator(writer, model);
            }
            for (PropertyModel propertyModel : morphiaCodec.getPlan().encodeOrder()) {
                encodeProperty(writer, propertyModel, value, encoderContext);
            }
            writer.writeEndDocument();
        } else {
            if (subtype == null) {
                subtype = morphiaCodec.codecForSubtype(type);
                if (handoffs != null && subtype != morphiaCodec) {
                    handoffs.putIfAbsent(type, subtype);
                }
            }
            subtype.encode(writer, value, encoderContext);
        }
    }

    /**
     * Encodes a property on the model
     *
     * @param writer         the writer
     * @param propertyModel  the property to encode
     * @param value          the value of the property
     * @param encoderContext the context
     * @since 2.3
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void encodeProperty(BsonWriter writer, PropertyModel propertyModel, Object value, EncoderContext encoderContext) {
        encodeValue(writer, encoderContext, propertyModel, propertyModel.getAccessor().get(value));
    }

    @Override
    public Class<T> getEncoderClass() {
        return morphiaCodec.getEncoderClass();
    }

    /**
     * @param value the value being encoded
     * @param model the model of this encoder's codec
     * @return true if this codec encodes the value itself rather than handing it to a subtype's codec: its class is the
     *         model's, or is mapped as it, as an anonymous subclass or a proxy is
     */
    protected boolean encodesDirectly(Object value, EntityModel model) {
        return areEquivalentTypes(value.getClass(), model.getType())
                || morphiaCodec.getDatastore().getMapper().mapEntity(value.getClass()) == model;
    }

    protected <S, V> boolean areEquivalentTypes(Class<S> t1, Class<V> t2) {
        return t1.equals(t2)
                || Collection.class.isAssignableFrom(t1) && Collection.class.isAssignableFrom(t2)
                || Map.class.isAssignableFrom(t1) && Map.class.isAssignableFrom(t2);
    }

    protected void encodeDiscriminator(BsonWriter writer, EntityModel model) {
        writer.writeString(model.discriminatorKey(), model.discriminator());
    }

    protected void encodeIdProperty(BsonWriter writer, Object instance, EncoderContext encoderContext, @Nullable PropertyModel idModel) {
        if (idModel != null) {
            Object id = idModel.getAccessor().get(instance);
            if (id == null && encoderContext.isEncodingCollectibleDocument()) {
                IdGenerator generator = getIdGenerator();
                if (generator != null) {
                    id = generator.generate();
                    idModel.getAccessor().set(instance, id);
                }
            }
            encodeValue(writer, encoderContext, idModel, id);
        }
    }

    protected void encodeValue(BsonWriter writer, EncoderContext encoderContext, PropertyModel model, @Nullable Object value) {
        if (model.shouldSerialize(value)) {
            writeValue(writer, encoderContext, model, value);
        }
    }

    @Nullable
    protected IdGenerator getIdGenerator() {
        if (idGenerator == null) {
            PropertyModel idModel = morphiaCodec.getEntityModel().getIdProperty();
            if (idModel != null && idModel.getNormalizedType().isAssignableFrom(ObjectId.class)) {
                idGenerator = OBJECT_ID_GENERATOR;
            }
        }

        return idGenerator;
    }

    protected MorphiaCodec<T> getMorphiaCodec() {
        return morphiaCodec;
    }

    protected void writeValue(BsonWriter writer, EncoderContext encoderContext, PropertyModel model, @Nullable Object value) {
        writer.writeName(model.getMappedName());
        if (value == null) {
            writer.writeNull();
        } else {
            encoderContext.encodeWithChildContext(morphiaCodec.getPlan().codec(model), writer, value);
        }
    }
}

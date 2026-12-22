package dev.morphia.mapping.codec.pojo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.Query;
import dev.morphia.query.UpdateException;
import dev.morphia.query.updates.UpdateOperator;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.query.updates.UpdateOperators.set;
import static dev.morphia.query.updates.UpdateOperators.unset;

/**
 * @param <T> the entity type
 * @hidden
 * @morphia.internal
 * @since 2.2
 */
@MorphiaInternal
public class MergingEncoder<T> extends EntityEncoder {
    private final Query<T> query;
    private final DocumentWriter setOperations;
    private final List<UpdateOperator> update = new ArrayList<>();

    /**
     * @param query        the query
     * @param morphiaCodec the codec
     * @param config
     * @hidden
     * @morphia.internal
     * @since 2.2
     */
    @MorphiaInternal
    public MergingEncoder(Query<T> query, MorphiaCodec<T> morphiaCodec, MorphiaConfig config) {
        super(morphiaCodec);
        this.query = query;
        setOperations = new DocumentWriter(config);
    }

    /**
     * @param entity
     * @return the update
     */
    public List<UpdateOperator> encode(Object entity) {
        encode(setOperations, entity, EncoderContext.builder().build());

        for (Entry<String, Object> entry : setOperations.getDocument().entrySet()) {
            update.add(set(entry.getKey(), entry.getValue()));
        }

        // a versioned entity always has its version's increment to send
        if (update.isEmpty() && versionProperty() == null) {
            throw new UpdateException("Nothing to update");
        }

        return update;
    }

    @Override
    protected void encodeDiscriminator(BsonWriter writer, EntityModel model) {
    }

    @Override
    protected void encodeIdProperty(BsonWriter writer, Object instance, EncoderContext encoderContext, @Nullable PropertyModel idModel) {
    }

    @Override
    protected void encodeValue(BsonWriter writer, EncoderContext encoderContext, PropertyModel model, @Nullable Object value) {
        if (model == versionProperty()) {
            // the update increments the version itself, and the server rejects setting or unsetting it as well
            return;
        }
        super.encodeValue(writer, encoderContext, model, value);
        if (!model.shouldSerialize(value) && !model.hasAnnotation(LoadOnly.class)) {
            update.add(unset(model.getMappedName()));
        }
    }

    @Nullable
    private PropertyModel versionProperty() {
        return getMorphiaCodec().getEntityModel().getVersionProperty();
    }
}

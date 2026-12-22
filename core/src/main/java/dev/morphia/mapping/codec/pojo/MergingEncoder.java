package dev.morphia.mapping.codec.pojo;

import java.util.Map.Entry;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.LoadOnly;
import dev.morphia.annotations.NotSaved;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.Query;
import dev.morphia.query.Update;
import dev.morphia.query.UpdateException;
import dev.morphia.query.updates.UpdateOperator;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.query.updates.UpdateOperators.inc;
import static dev.morphia.query.updates.UpdateOperators.set;
import static dev.morphia.query.updates.UpdateOperators.unset;

/**
 * @param <T> the entity type
 * @morphia.internal
 * @since 2.2
 */
@MorphiaInternal
public class MergingEncoder<T> extends EntityEncoder {
    private final Query<T> query;
    private final DocumentWriter setOperations;
    private Update<T> update;

    /**
     * @param query        the query
     * @param morphiaCodec the codec
     * @morphia.internal
     * @since 2.2
     */
    @MorphiaInternal
    public MergingEncoder(Query<T> query, MorphiaCodec<T> morphiaCodec) {
        super(morphiaCodec);
        this.query = query;
        setOperations = new DocumentWriter(morphiaCodec.getMapper().getConfig());
    }

    /**
     * @param entity
     * @return the update
     */
    public Update<T> encode(Object entity) {
        encode(setOperations, entity, EncoderContext.builder().build());

        for (Entry<String, Object> entry : setOperations.getDocument().entrySet()) {
            add(set(entry.getKey(), entry.getValue()));
        }

        if (update == null) {
            PropertyModel version = versionProperty();
            if (version == null) {
                throw new UpdateException("Nothing to update");
            }
            // a versioned entity always has its version's increment to send
            add(inc(version.getName(), 1L));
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
        if (!model.shouldSerialize(value) && !model.hasAnnotation(LoadOnly.class) && !model.hasAnnotation(NotSaved.class)) {
            add(unset(model.getMappedName()));
        }
    }

    @Nullable
    private PropertyModel versionProperty() {
        return getMorphiaCodec().getEntityModel().getVersionProperty();
    }

    private void add(UpdateOperator operator) {
        if (update == null) {
            update = query.update(operator);
        } else {
            update.add(operator);
        }
    }
}

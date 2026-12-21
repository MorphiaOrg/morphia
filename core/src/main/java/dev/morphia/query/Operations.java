package dev.morphia.query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.sofia.Sofia;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;

import static dev.morphia.query.updates.UpdateOperators.inc;

/**
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public class Operations {
    private final MorphiaDatastore datastore;

    private final boolean validate;

    private final EntityModel model;
    private final List<UpdateOperator> updates = new ArrayList<>();

    /**
     * @param datastore the datastore
     * @param model     the entity model
     * @param updates   the updates
     * @param validate  validate or not
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Operations(MorphiaDatastore datastore, @Nullable EntityModel model, List<UpdateOperator> updates, boolean validate) {
        this.datastore = datastore;
        this.validate = validate;
        this.model = model;
        updates.forEach(this::add);
    }

    /**
     * @param update the update operator to add
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void add(UpdateOperator update) {
        update.validate(validate);
        update.model(model);
        update.datastore(datastore);
        updates.add(update);
    }

    private void versionUpdate(@Nullable EntityModel entityModel) {
        if (entityModel != null) {
            PropertyModel versionField = entityModel.getVersionProperty();
            if (versionField != null) {
                String version = versionField.getMappedName();
                boolean already = updates.stream()
                        .filter(f -> f.operator().equals("$inc"))
                        .anyMatch(f -> f.field().equals(version));
                if (!already) {
                    add(inc(version));
                }
            }
        }
    }

    /**
     * @param datastore the datastore to use for encoding
     * @return the update document
     * @throws ValidationException if an operator is repeated on a field
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Document toDocument(MorphiaDatastore datastore) {
        var document = new Document();
        versionUpdate(model);
        for (UpdateOperator update : updates) {
            encode(datastore, update).forEach((operator, value) -> {
                Document fields = (Document) document.computeIfAbsent(operator, o -> new Document());
                ((Document) value).forEach((field, operand) -> add(fields, operator, field, operand));
            });
        }

        return document;
    }

    private static void add(Document fields, String operator, String field, @Nullable Object operand) {
        if (!fields.containsKey(field)) {
            fields.put(field, operand);
        } else if (operator.equals("$bit") && fields.get(field) instanceof Document current && operand instanceof Document added
                && Collections.disjoint(current.keySet(), added.keySet())) {
            // and, or and xor are all sent as $bit, which takes several on one field and applies them in order
            current.putAll(added);
        } else {
            throw new ValidationException(Sofia.repeatedUpdateOperator(operator, field));
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private Document encode(MorphiaDatastore datastore, UpdateOperator update) {
        var codecRegistry = datastore.getCodecRegistry();
        var writer = new DocumentWriter(datastore.getMapper().getConfig());
        ((Codec) codecRegistry.get(update.getClass()))
                .encode(writer, update, EncoderContext.builder().build());
        return writer.getDocument();
    }

}

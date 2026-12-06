package dev.morphia.query;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.PathTarget;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.sofia.Sofia;

import org.bson.Document;

/**
 * Defines a query projection
 *
 * @param <T> the query's type
 */
public class Projection<T> {
    private Query<T> owner;

    private boolean disableValidation;

    private List<String> includes;
    private List<String> excludes;
    private String arrayField;
    private ArraySlice slice;
    private Meta meta;
    private Boolean knownFields;

    Projection() {
    }

    @SuppressWarnings("unchecked")
    <O> Projection<O> owner(Query<O> owner) {
        this.owner = (Query<T>) owner;
        return (Projection<O>) this;
    }

    /**
     * @param disableValidation true to disable field name validation
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void disableValidation(boolean disableValidation) {

        this.disableValidation = disableValidation;
    }

    /**
     * Excludes fields from the returned documents. The _id field is always included unless excluded here.
     *
     * @param fields the fields to exclude
     * @return this
     * @see <a href="https://docs.mongodb.com/manual/tutorial/project-fields-from-query-results/">Project Fields to Return from Query</a>
     */
    public Query<T> exclude(String... fields) {
        if (excludes == null) {
            excludes = new ArrayList<>();
        }
        excludes.addAll(List.of(fields));
        validateProjections();
        return owner;
    }

    /**
     * Rejects what the server rejects: including some fields while excluding others, where only {@code _id} may be
     * excluded beside included fields. A {@code $slice} or {@code $meta} projection may sit beside either form.
     */
    private void validateProjections() {
        if (includes != null && excludes != null) {
            if (excludes.size() > 1 || !"_id".equals(excludes.get(0))) {
                throw new ValidationException(Sofia.mixedProjections());
            }
        }
    }

    /**
     * Adds a field to the projection clause. The _id field is always included unless explicitly suppressed.
     *
     * @param fields the fields to include
     * @return this
     * @see <a href="https://docs.mongodb.com/manual/tutorial/project-fields-from-query-results/">Project Fields to Return from Query</a>
     */
    public Query<T> include(String... fields) {
        if (includes == null) {
            includes = new ArrayList<>();
        }
        includes.addAll(List.of(fields));
        validateProjections();
        return owner;
    }

    /**
     * Configure the project to only return known, mapped fields
     *
     * @return this
     */
    public Query<T> knownFields() {
        knownFields = true;
        return owner;
    }

    /**
     * Converts this to Document form
     *
     * @param mapper the Mapper to use
     * @param type   the entity type
     * @return the projection document, or null if nothing is projected
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Document map(Mapper mapper, Class<?> type) {
        boolean sliced = arrayField != null && slice != null;
        if (includes == null && excludes == null && !sliced && meta == null) {
            return Boolean.TRUE.equals(knownFields) ? knownFields(mapper, type) : null;
        }
        // One document holds every form: the included and excluded fields, then the slice, then the meta field.
        Document projection = project(mapper, type);
        if (sliced) {
            projection.putAll(slice(mapper, type));
        }
        if (meta != null) {
            projection.putAll(meta(mapper, type));
        }
        return projection;
    }

    private void iterate(Mapper mapper, Document projection, Class<?> clazz, @Nullable List<String> fields,
            int include) {
        if (fields != null) {
            for (String field : fields) {
                String key = disableValidation ? field : new PathTarget(mapper, mapper.getEntityModel(clazz), field).translatedPath();
                projection.put(key, include);
            }
        }
    }

    private Document knownFields(Mapper mapper, Class<?> clazz) {
        Document projection = new Document();
        // a property's mapped name is already its path
        for (PropertyModel property : mapper.getEntityModel(clazz).getProperties()) {
            projection.put(property.getMappedName(), 1);
        }

        return projection;
    }

    private Document meta(Mapper mapper, Class<?> clazz) {
        String fieldName = new PathTarget(mapper, clazz, meta.field(), false).translatedPath();
        return new Document(fieldName, meta.toDatabase().get(meta.field()));
    }

    private Document project(Mapper mapper, Class<?> clazz) {
        Document projection = new Document();
        iterate(mapper, projection, clazz, includes, 1);
        iterate(mapper, projection, clazz, excludes, 0);

        if (isIncluding() && !clazz.equals(Document.class)) {
            EntityModel model = mapper.getEntityModel(clazz);
            if (model.useDiscriminator()) {
                projection.put(model.discriminatorKey(), 1);
            }
        }

        return projection;
    }

    private Document slice(Mapper mapper, Class<?> clazz) {
        String fieldName = disableValidation
                ? arrayField
                : new PathTarget(mapper, mapper.getEntityModel(clazz), arrayField).translatedPath();
        return new Document(fieldName, slice.toDatabase());
    }

    boolean isIncluding() {
        return includes != null && !includes.isEmpty();
    }

    /**
     * @return true if this projection returns documents that differ from what is stored, i.e. anything other than no
     *         projection at all or one listing exactly the mapped fields
     */
    boolean isPartial() {
        return includes != null || excludes != null || (arrayField != null && slice != null) || meta != null
                || Boolean.TRUE.equals(knownFields);
    }

    /**
     * Adds an sliced array field to a projection.
     *
     * @param field the field to project
     * @param slice the options for projecting an array field
     * @return this
     * @mongodb.driver.manual /reference/operator/projection/slice/ $slice
     * @see <a href="https://docs.mongodb.com/manual/tutorial/project-fields-from-query-results/">Project Fields to Return from Query</a>
     */
    public Query<T> project(String field, ArraySlice slice) {
        this.arrayField = field;
        this.slice = slice;
        validateProjections();
        return owner;
    }

    /**
     * Adds a metadata field to a projection.
     *
     * @param meta the metadata option for projecting
     * @return this
     * @mongodb.driver.manual reference/operator/projection/meta/ $meta
     * @see <a href="https://docs.mongodb.com/manual/tutorial/project-fields-from-query-results/">Project Fields to Return from Query</a>
     */
    public Query<T> project(Meta meta) {
        this.meta = meta;
        validateProjections();
        return owner;
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", Projection.class.getSimpleName() + "[", "]")
                .add("includes=" + includes)
                .add("excludes=" + excludes)
                .add("arrayField='" + arrayField + "'")
                .add("slice=" + slice)
                .add("meta=" + meta)
                .add("knownFields=" + knownFields)
                .toString();
    }
}

package dev.morphia.query;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.sofia.Sofia;

/**
 * Used for sorting query results or defining a sort stage in an aggregation pipeline
 *
 * @aggregation.expression $sort
 * @since 1.3
 */
public class Sort {
    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public static final String NATURAL = "$natural";
    private final String field;
    private final int order;
    @Nullable
    private final Meta meta;

    /**
     * Creates a sort on a field with a direction.
     * <ul>
     * <li>1 to specify ascending order.</li>
     * <li>-1 to specify descending order.</li>
     * </ul>
     *
     * @param field the field
     * @param order the order
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected Sort(String field, int order) {
        this.field = field;
        this.order = order;
        this.meta = null;
    }

    private Sort(Meta meta) {
        this.field = meta.field();
        this.order = 0;
        this.meta = meta;
    }

    /**
     * Creates an ascending sort on a field
     *
     * @param field the field
     * @return the Sort instance
     */
    public static Sort ascending(String field) {
        return new Sort(field, 1);
    }

    /**
     * Creates a descending sort on a field
     *
     * @param field the field
     * @return the Sort instance
     */
    public static Sort descending(String field) {
        return new Sort(field, -1);
    }

    /**
     * Creates an ascending sort on a field
     *
     * @return the Sort instance
     * @query.filter $natural
     */
    public static Sort naturalAscending() {
        return new Sort(NATURAL, 1);
    }

    /**
     * Creates a descending natural sort on a field
     *
     * @return the Sort instance
     * @query.filter $natural
     */
    public static Sort naturalDescending() {
        return new Sort(NATURAL, -1);
    }

    /**
     * Creates a sort by query metadata, such as a {@code $text} search's score: {@code { score: { $meta: "textScore" } }}.
     * Unlike {@link FindOptions#sort(Meta)}, it doesn't add the metadata to the projection, and it can sit anywhere
     * among the other keys of {@link FindOptions#sort(Sort...)}. Only a find's sort takes it.
     *
     * @param meta the metadata to sort by, named by its field
     * @return the new sort
     * @since 3.0
     */
    public static Sort meta(Meta meta) {
        return new Sort(meta);
    }

    /**
     * Returns the sort order.
     * <ul>
     * <li>1 for ascending order.</li>
     * <li>-1 for descending order.</li>
     * </ul>
     *
     * @return the sort order
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public int getOrder() {
        if (meta != null) {
            throw new UnsupportedOperationException(Sofia.metaSortFindOnly());
        }
        return order;
    }

    /**
     * @return the sort's value in a sort document: its order, or a metadata sort's {@code { $meta: ... }}
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Object getValue() {
        return meta != null ? meta.toDatabase().get(field) : order;
    }

    /**
     * @return the sort field
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public String getField() {
        return field;
    }
}

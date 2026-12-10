package dev.morphia.query;

import com.mongodb.lang.Nullable;

import dev.morphia.Datastore;
import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.Document;

/**
 * A factory for queries.
 *
 * @morphia.internal
 * @see Query
 */
@MorphiaInternal
public interface QueryFactory {

    /**
     * Creates a new query for the given type.
     *
     * @param datastore the datastore
     * @param type      the query type
     * @param options   the find options
     * @param <T>       the query type
     * @return the new query
     */
    default <T> Query<T> createQuery(Datastore datastore, Class<T> type, FindOptions options) {
        return createQuery(datastore, type, options, null);
    }

    /**
     * Creates and returns a {@link Query} for the given arguments. The last argument is optional and may be {@code null}.
     *
     * @param datastore the Datastore to use
     * @param type      the type of the result
     * @param options   the find options
     * @param query     the Document containing the query structure
     * @param <T>       the type of the result
     * @return the query
     */
    <T> Query<T> createQuery(Datastore datastore, Class<T> type, FindOptions options, @Nullable Document query);
}

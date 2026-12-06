package dev.morphia.query;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.mongodb.CursorType;
import com.mongodb.ExplainVerbosity;
import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.Collation;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.lang.Nullable;

import dev.morphia.DeleteOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.updates.UpdateOperator;

import org.bson.BsonValue;
import org.bson.Document;

/**
 * @param <T> The java type to query against
 */
@SuppressWarnings("removal")
public interface Query<T> extends Iterable<T> {

    /**
     * Deletes elements matching this query
     *
     * @return the results
     * @see DeleteOptions
     */
    default DeleteResult delete() {
        return delete(new DeleteOptions());
    }

    /**
     * Adds filters to this query. This operation is cumulative.
     *
     * @param filters the filters to add
     * @return this
     */
    Query<T> filter(Filter... filters);

    /**
     * Count the total number of values in the result, ignoring limit and offset
     *
     * @return the count
     * @since 1.3
     */
    long count();

    /**
     * Count the total number of values in the result, ignoring limit and offset
     *
     * @param options the options to apply to the count operation
     * @return the count
     * @since 1.3
     */
    long count(CountOptions options);

    /**
     * Deletes documents matching this query. Optionally deleting the first or all matched documents.
     *
     * @param options the options to apply
     * @return the results
     */
    DeleteResult delete(DeleteOptions options);

    /**
     * Turns off validation (for all calls made after)
     *
     * @return this
     */
    Query<T> disableValidation();

    /**
     * Turns on validation (for all calls made after); by default validation is on
     *
     * @return this
     */
    Query<T> enableValidation();

    /**
     * Provides information on the query plan. The query plan is the plan the server uses to find the matches for a query. This information
     * may be useful when optimizing a query.
     *
     * @return Map describing the process used to return the query results.
     * @mongodb.driver.manual reference/operator/meta/explain/ explain
     */
    Map<String, Object> explain();

    /**
     * Provides information on the query plan. The query plan is the plan the server uses to find the matches for a query. This information
     * may be useful when optimizing a query.
     *
     * @param verbosity the verbosity of the explanation
     * @return Map describing the process used to return the query results.
     * @mongodb.driver.manual reference/operator/meta/explain/ explain
     * @since 2.2
     */
    Map<String, Object> explain(ExplainVerbosity verbosity);

    /**
     * @return The query logged during the previous execution of this query
     * @since 2.3
     */
    String getLoggedQuery();

    /**
     * Deletes an entity from the database and returns it.
     *
     * @return the deleted entity
     */
    @Nullable
    default T findAndDelete() {
        return findAndDelete(new FindAndDeleteOptions());
    }

    /**
     * Deletes an entity from the database and returns it.
     *
     * @param options the options to apply
     * @return the deleted entity
     */
    @Nullable
    T findAndDelete(FindAndDeleteOptions options);

    /**
     * Gets the first entity in the result set. Obeys the {@link Query} offset value.
     *
     * @return the only instance in the result, or null if the result set is empty.
     * @since 1.5
     */
    @Nullable
    T first();

    /**
     * Execute the query and get the results.
     *
     * @return a MorphiaCursor
     * @since 2.0
     */
    MorphiaCursor<T> iterator();

    /**
     * Create a modify operation based on this query
     *
     * @param first   the first and required update operator
     * @param updates lists the set of updates to apply
     * @return the modify operation
     */
    @Nullable
    default T modify(UpdateOperator first, UpdateOperator... updates) {
        return modify(new ModifyOptions(), first, updates);
    }

    /**
     * Create a modify operation based on this query
     *
     * @param updates lists the set of updates to apply
     * @param first   the first and required update operator
     * @param options the options to apply
     * @return the modify operation
     * @since 2.3
     */
    @Nullable
    T modify(ModifyOptions options, UpdateOperator first, UpdateOperator... updates);

    /**
     * Provides a {@link Stream} representation of the results of this query.
     *
     * @return the stream
     * @since 2.2
     */
    Stream<T> stream();

    /**
     * Creates an update operation based on this query
     *
     * @param updates lists the set of updates to apply
     * @return the update operation
     */
    default UpdateResult update(UpdateOperator... updates) {
        return update(new UpdateOptions(), updates);
    }

    /**
     * Creates an update operation based on this query
     *
     * @param updates lists the set of updates to apply
     * @param options the options to apply
     * @return the update operation
     * @since 2.3
     */
    UpdateResult update(UpdateOptions options, UpdateOperator... updates);

    /**
     * Creates an update operation based on this query
     *
     * @param first  the first and required stage
     * @param stages any remaining stages
     * @return the update operation
     * @since 2.3
     */
    default UpdateResult update(Stage first, Stage... stages) {
        return update(new UpdateOptions(), first, stages);
    }

    /**
     * Creates an update operation based on this query
     *
     * @param first   the first and required stage
     * @param updates lists the set of updates to apply
     * @param options the options to apply
     * @return the update operation
     * @since 2.3
     */
    UpdateResult update(UpdateOptions options, Stage first, Stage... updates);

    // The options below shape the find (iterator, stream, toList, first and explain) and are ignored by count, delete,
    // update, modify and findAndDelete, except collection, which every operation on this query uses.

    /**
     * Enables writing to temporary files on the server while running the find.
     *
     * @param allowDiskUse true to allow disk use
     * @return this
     * @since 3.0
     */
    Query<T> allowDiskUse(Boolean allowDiskUse);

    /**
     * Sets the number of documents to return per batch.
     *
     * @param batchSize the batch size
     * @return this
     * @since 3.0
     */
    Query<T> batchSize(int batchSize);

    /**
     * Sets the collation to use.
     *
     * @param collation the collation
     * @return this
     * @since 3.0
     */
    Query<T> collation(Collation collation);

    /**
     * Runs this query, and any write made through it, against the named collection instead of the entity's.
     *
     * @param collection the collection name
     * @return this
     * @since 3.0
     */
    Query<T> collection(String collection);

    /**
     * Sets the comment to attach to the query.
     *
     * @param comment the comment
     * @return this
     * @since 3.0
     */
    Query<T> comment(String comment);

    /**
     * Sets the comment to attach to the query.
     *
     * @param comment the comment
     * @return this
     * @since 3.0
     */
    Query<T> comment(BsonValue comment);

    /**
     * Sets the cursor type.
     *
     * @param cursorType the cursor type
     * @return this
     * @since 3.0
     */
    Query<T> cursorType(CursorType cursorType);

    /**
     * Sets the index to use, as an index specification.
     *
     * @param hint the index specification
     * @return this
     * @since 3.0
     */
    Query<T> hint(Document hint);

    /**
     * Sets the index to use, by name.
     *
     * @param hint the index name
     * @return this
     * @since 3.0
     */
    Query<T> hintString(String hint);

    /**
     * Sets the index to use, by name. The same as {@link #hintString(String)}.
     *
     * @param hint the index name
     * @return this
     * @since 3.0
     */
    Query<T> hint(String hint);

    /**
     * Sets the variables the query can refer to with {@code $$}.
     *
     * @param variables the variables
     * @return this
     * @since 3.0
     */
    Query<T> let(Document variables);

    /**
     * Sets the maximum number of documents to return.
     *
     * @param limit the limit
     * @return this
     * @since 3.0
     */
    Query<T> limit(int limit);

    /**
     * Records the query sent to the server so {@link #getLoggedQuery()} can return it. Turns on profiling while the query runs.
     *
     * @return this
     * @since 3.0
     */
    Query<T> logQuery();

    /**
     * Sets the exclusive upper bound for a specific index.
     *
     * @param max the upper bound
     * @return this
     * @since 3.0
     */
    Query<T> max(Document max);

    /**
     * Sets how long the server waits for new documents on a tailable await cursor.
     *
     * @param maxAwaitTime the time
     * @param timeUnit     the time unit
     * @return this
     * @since 3.0
     */
    Query<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit);

    /**
     * Sets the maximum execution time on the server.
     *
     * @param maxTime  the time
     * @param timeUnit the time unit
     * @return this
     * @since 3.0
     */
    Query<T> maxTime(long maxTime, TimeUnit timeUnit);

    /**
     * Sets the inclusive lower bound for a specific index.
     *
     * @param min the lower bound
     * @return this
     * @since 3.0
     */
    Query<T> min(Document min);

    /**
     * Stops the server timing out idle cursors.
     *
     * @param noCursorTimeout true to keep idle cursors open
     * @return this
     * @since 3.0
     */
    Query<T> noCursorTimeout(boolean noCursorTimeout);

    /**
     * Returns partial results from a sharded cluster if some shards are down.
     *
     * @param partial true to allow partial results
     * @return this
     * @since 3.0
     */
    Query<T> partial(boolean partial);

    /**
     * Sets the read concern for the find. Writes and counts made through this query don't use it.
     *
     * @param readConcern the read concern
     * @return this
     * @since 3.0
     */
    Query<T> readConcern(ReadConcern readConcern);

    /**
     * Sets the read preference for the find. Writes and counts made through this query don't use it.
     *
     * @param readPreference the read preference
     * @return this
     * @since 3.0
     */
    Query<T> readPreference(ReadPreference readPreference);

    /**
     * Returns only the index keys of the matched documents.
     *
     * @param returnKey true to return only the keys
     * @return this
     * @since 3.0
     */
    Query<T> returnKey(boolean returnKey);

    /**
     * Adds a {@code $recordId} field to each returned document.
     *
     * @param showRecordId true to add the record id
     * @return this
     * @since 3.0
     */
    Query<T> showRecordId(boolean showRecordId);

    /**
     * Sets the number of documents to skip.
     *
     * @param skip the number to skip
     * @return this
     * @since 3.0
     */
    Query<T> skip(int skip);

    /**
     * Sets the sort order.
     *
     * @param sorts the sort keys
     * @return this
     * @since 3.0
     */
    Query<T> sort(Sort... sorts);

    /**
     * Sets the sort order as a document.
     *
     * @param sort the sort document
     * @return this
     * @since 3.0
     */
    Query<T> sort(Document sort);

    /**
     * Sorts by a metadata value, adding it to the projection.
     *
     * @param meta the metadata to sort by
     * @return this
     * @since 3.0
     */
    Query<T> sort(Meta meta);

    /**
     * Sorts by a metadata value and then the given keys, adding the metadata to the projection.
     *
     * @param meta  the metadata to sort by
     * @param sorts the remaining sort keys
     * @return this
     * @since 3.0
     */
    Query<T> sort(Meta meta, Sort... sorts);

    /**
     * Sets the timeout mode.
     *
     * @param timeoutMode the timeout mode
     * @return this
     * @since 3.0
     */
    Query<T> timeoutMode(TimeoutMode timeoutMode);

    /**
     * Sets the fields to return. The projection's methods return this query.
     *
     * @return the projection
     * @since 3.0
     */
    Projection<T> projection();

    /**
     * Runs the query and collects the results.
     *
     * @return the results
     * @since 3.0
     */
    default List<T> toList() {
        try (MorphiaCursor<T> cursor = iterator()) {
            return cursor.toList();
        }
    }
}

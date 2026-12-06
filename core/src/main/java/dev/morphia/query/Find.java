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
import com.mongodb.lang.Nullable;

import org.bson.BsonValue;
import org.bson.Document;

/**
 * A find over a {@link Query}'s filters, configured with the driver's find options. Nothing runs until it's iterated.
 *
 * @param <T> the type found
 * @since 3.0
 */
public interface Find<T> extends Iterable<T> {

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
     * @return The query logged during the previous execution of this find
     * @since 2.3
     */
    String getLoggedQuery();

    /**
     * Gets the first entity in the result set. Obeys {@link #skip(int)}.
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
     * Provides a {@link Stream} representation of the results of this find.
     *
     * @return the stream
     * @since 2.2
     */
    Stream<T> stream();

    /**
     * Enables writing to temporary files on the server while running the find.
     *
     * @param allowDiskUse true to allow disk use
     * @return this
     * @since 3.0
     */
    Find<T> allowDiskUse(Boolean allowDiskUse);

    /**
     * Sets the number of documents to return per batch.
     *
     * @param batchSize the batch size
     * @return this
     * @since 3.0
     */
    Find<T> batchSize(int batchSize);

    /**
     * Sets the collation to use.
     *
     * @param collation the collation
     * @return this
     * @since 3.0
     */
    Find<T> collation(Collation collation);

    /**
     * Sets the comment to attach to the query.
     *
     * @param comment the comment
     * @return this
     * @since 3.0
     */
    Find<T> comment(String comment);

    /**
     * Sets the comment to attach to the query.
     *
     * @param comment the comment
     * @return this
     * @since 3.0
     */
    Find<T> comment(BsonValue comment);

    /**
     * Sets the cursor type.
     *
     * @param cursorType the cursor type
     * @return this
     * @since 3.0
     */
    Find<T> cursorType(CursorType cursorType);

    /**
     * Sets the index to use, as an index specification.
     *
     * @param hint the index specification
     * @return this
     * @since 3.0
     */
    Find<T> hint(Document hint);

    /**
     * Sets the index to use, by name.
     *
     * @param hint the index name
     * @return this
     * @since 3.0
     */
    Find<T> hintString(String hint);

    /**
     * Sets the index to use, by name. The same as {@link #hintString(String)}.
     *
     * @param hint the index name
     * @return this
     * @since 3.0
     */
    Find<T> hint(String hint);

    /**
     * Sets the variables the query can refer to with {@code $$}.
     *
     * @param variables the variables
     * @return this
     * @since 3.0
     */
    Find<T> let(Document variables);

    /**
     * Sets the maximum number of documents to return.
     *
     * @param limit the limit
     * @return this
     * @since 3.0
     */
    Find<T> limit(int limit);

    /**
     * Records the query sent to the server so {@link #getLoggedQuery()} can return it. Turns on profiling while the query runs.
     *
     * @return this
     * @since 3.0
     */
    Find<T> logQuery();

    /**
     * Sets the exclusive upper bound for a specific index.
     *
     * @param max the upper bound
     * @return this
     * @since 3.0
     */
    Find<T> max(Document max);

    /**
     * Sets how long the server waits for new documents on a tailable await cursor.
     *
     * @param maxAwaitTime the time
     * @param timeUnit     the time unit
     * @return this
     * @since 3.0
     */
    Find<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit);

    /**
     * Sets the maximum execution time on the server.
     *
     * @param maxTime  the time
     * @param timeUnit the time unit
     * @return this
     * @since 3.0
     */
    Find<T> maxTime(long maxTime, TimeUnit timeUnit);

    /**
     * Sets the inclusive lower bound for a specific index.
     *
     * @param min the lower bound
     * @return this
     * @since 3.0
     */
    Find<T> min(Document min);

    /**
     * Stops the server timing out idle cursors.
     *
     * @param noCursorTimeout true to keep idle cursors open
     * @return this
     * @since 3.0
     */
    Find<T> noCursorTimeout(boolean noCursorTimeout);

    /**
     * Returns partial results from a sharded cluster if some shards are down.
     *
     * @param partial true to allow partial results
     * @return this
     * @since 3.0
     */
    Find<T> partial(boolean partial);

    /**
     * Sets the read concern for this find.
     *
     * @param readConcern the read concern
     * @return this
     * @since 3.0
     */
    Find<T> readConcern(ReadConcern readConcern);

    /**
     * Sets the read preference for this find.
     *
     * @param readPreference the read preference
     * @return this
     * @since 3.0
     */
    Find<T> readPreference(ReadPreference readPreference);

    /**
     * Returns only the index keys of the matched documents.
     *
     * @param returnKey true to return only the keys
     * @return this
     * @since 3.0
     */
    Find<T> returnKey(boolean returnKey);

    /**
     * Adds a {@code $recordId} field to each returned document.
     *
     * @param showRecordId true to add the record id
     * @return this
     * @since 3.0
     */
    Find<T> showRecordId(boolean showRecordId);

    /**
     * Sets the number of documents to skip.
     *
     * @param skip the number to skip
     * @return this
     * @since 3.0
     */
    Find<T> skip(int skip);

    /**
     * Sets the sort order.
     *
     * @param sorts the sort keys
     * @return this
     * @since 3.0
     */
    Find<T> sort(Sort... sorts);

    /**
     * Sets the sort order as a document.
     *
     * @param sort the sort document
     * @return this
     * @since 3.0
     */
    Find<T> sort(Document sort);

    /**
     * Sorts by a metadata value, adding it to the projection.
     *
     * @param meta the metadata to sort by
     * @return this
     * @since 3.0
     */
    Find<T> sort(Meta meta);

    /**
     * Sorts by a metadata value and then the given keys, adding the metadata to the projection.
     *
     * @param meta  the metadata to sort by
     * @param sorts the remaining sort keys
     * @return this
     * @since 3.0
     */
    Find<T> sort(Meta meta, Sort... sorts);

    /**
     * Sets the timeout mode.
     *
     * @param timeoutMode the timeout mode
     * @return this
     * @since 3.0
     */
    Find<T> timeoutMode(TimeoutMode timeoutMode);

    /**
     * Sets the fields to return. The projection's methods return this find.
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

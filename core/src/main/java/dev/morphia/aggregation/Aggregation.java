package dev.morphia.aggregation;

import java.util.List;
import java.util.concurrent.TimeUnit;

import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.WriteConcern;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.Collation;

import dev.morphia.aggregation.stages.Stage;
import dev.morphia.query.MorphiaCursor;

import org.bson.Document;

/**
 * @param <T> The initial type of the aggregation. Used for collection name resolution.
 * @since 2.0
 */
public interface Aggregation<T> extends AutoCloseable, Iterable<T> {
    /**
     * Appends the stages to this aggregation's pipeline.
     * 
     * @param stages the stages to add
     * @return this
     * @since 3.0
     */
    Aggregation<T> pipeline(Stage... stages);

    /**
     * Appends the stages to this aggregation's pipeline.
     *
     * @param stages the stages to add
     * @return this
     * @since 3.0
     */
    default Aggregation<T> pipeline(List<Stage> stages) {
        return pipeline(stages.toArray(new Stage[0]));
    }

    @Override
    MorphiaCursor<T> iterator();

    /**
     * Executes the aggregation pipeline and collects all results into a list.
     *
     * @return a list containing all results of the aggregation
     */
    default List<T> toList() {
        try (var iterator = iterator()) {
            return iterator.toList();
        }
    }

    // An aggregation with a $out or $merge stage runs when that stage is added, so its options must be set before then: the setters
    // below throw once it has run.

    /**
     * Enables writing to temporary files on the server.
     *
     * @param allowDiskUse true to allow disk use
     * @return this
     * @since 3.0
     */
    Aggregation<T> allowDiskUse(boolean allowDiskUse);

    /**
     * Sets the number of documents to return per batch.
     *
     * @param batchSize the batch size
     * @return this
     * @since 3.0
     */
    Aggregation<T> batchSize(int batchSize);

    /**
     * Lets a {@code $out} or {@code $merge} stage write documents that fail the target's validation.
     *
     * @param bypassDocumentValidation true to bypass validation
     * @return this
     * @since 3.0
     */
    Aggregation<T> bypassDocumentValidation(boolean bypassDocumentValidation);

    /**
     * Sets the collation to use.
     *
     * @param collation the collation
     * @return this
     * @since 3.0
     */
    Aggregation<T> collation(Collation collation);

    /**
     * Runs this aggregation against the named collection instead of the source type's. Not allowed on a database-level aggregation.
     *
     * @param collection the collection name
     * @return this
     * @since 3.0
     */
    Aggregation<T> collection(String collection);

    /**
     * Sets the comment to attach to the aggregation.
     *
     * @param comment the comment
     * @return this
     * @since 3.0
     */
    Aggregation<T> comment(String comment);

    /**
     * Runs this database-level aggregation on the named database, such as {@code admin} for {@code $currentOp}. Only allowed on a
     * database-level aggregation.
     *
     * @param database the database name
     * @return this
     * @since 3.0
     */
    Aggregation<T> database(String database);

    /**
     * Sets the index to use, by name.
     *
     * @param hint the index name
     * @return this
     * @since 3.0
     */
    Aggregation<T> hint(String hint);

    /**
     * Sets the index to use, as an index specification.
     *
     * @param hint the index specification
     * @return this
     * @since 3.0
     */
    Aggregation<T> hint(Document hint);

    /**
     * Sets the variables the pipeline can refer to with {@code $$}.
     *
     * @param variables the variables
     * @return this
     * @since 3.0
     */
    Aggregation<T> let(Document variables);

    /**
     * Sets how long the server waits for new documents on a tailable await cursor.
     *
     * @param maxAwaitTime the time
     * @param timeUnit     the time unit
     * @return this
     * @since 3.0
     */
    Aggregation<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit);

    /**
     * Sets the maximum execution time on the server.
     *
     * @param maxTime  the time
     * @param timeUnit the time unit
     * @return this
     * @since 3.0
     */
    Aggregation<T> maxTime(long maxTime, TimeUnit timeUnit);

    /**
     * Sets the read concern.
     *
     * @param readConcern the read concern
     * @return this
     * @since 3.0
     */
    Aggregation<T> readConcern(ReadConcern readConcern);

    /**
     * Sets the read preference.
     *
     * @param readPreference the read preference
     * @return this
     * @since 3.0
     */
    Aggregation<T> readPreference(ReadPreference readPreference);

    /**
     * Sets the timeout mode.
     *
     * @param timeoutMode the timeout mode
     * @return this
     * @since 3.0
     */
    Aggregation<T> timeoutMode(TimeoutMode timeoutMode);

    /**
     * Sets the write concern for a {@code $out} or {@code $merge} stage.
     *
     * @param writeConcern the write concern
     * @return this
     * @since 3.0
     */
    Aggregation<T> writeConcern(WriteConcern writeConcern);
}

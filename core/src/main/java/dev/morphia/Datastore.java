package dev.morphia;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import com.mongodb.ClientSessionOptions;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationOptions;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Query;
import dev.morphia.sofia.Sofia;
import dev.morphia.transactions.MorphiaSession;
import dev.morphia.transactions.MorphiaTransaction;

import org.bson.Document;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;

/**
 * Datastore interface to get/delete/save objects
 */
@SuppressWarnings({ "UnusedReturnValue", "unused" })
public interface Datastore {
    /**
     * Returns a new aggregation bound without an initial type. Calls to this method define the collection to be used via the options
     * passed.
     *
     * @param options the aggregation options including the collection name
     * @return the aggregation pipeline
     * @since 3.0
     * @see AggregationOptions#collection(String)
     */
    default Aggregation<Document> aggregate(AggregationOptions options) {
        Objects.requireNonNull(options.collection(), Sofia.aggregationCollectionName());
        return aggregate(Document.class, Document.class, options);
    }

    /**
     * Returns a new query bound to the kind (a specific {@link MongoCollection})
     *
     * @param source The class to create aggregation against
     * @param <S>    the source type
     * @return the aggregation pipeline
     * @since 2.0
     */
    default <S> Aggregation<S> aggregate(Class<S> source) {
        return aggregate(source, source, aggregationOptions());
    }

    /**
     * Returns a new aggregation bound to the kind (a specific {@link MongoCollection})
     *
     * @param source  The class to create aggregation against
     * @param options the aggregation options
     * @param <S>     the source type
     * @return the aggregation pipeline
     * @since 3.0
     */
    default <S> Aggregation<S> aggregate(Class<S> source, AggregationOptions options) {
        return aggregate(source, source, options);
    }

    /**
     * Returns a new query bound to the kind (a specific {@link MongoCollection})
     *
     * @param source The class to create aggregation against
     * @param target The class to use as the result type
     * @param <S>    the source type
     * @param <T>    the target type
     * @return the aggregation pipeline
     * @since 3.0
     */
    default <S, T> Aggregation<T> aggregate(Class<S> source, Class<T> target) {
        return aggregate(source, target, aggregationOptions());
    }

    /**
     * Returns a new aggregation bound to the kind (a specific {@link MongoCollection}). To specify an alternate collection as the
     * source collection use {@link AggregationOptions#collection(String)}.
     *
     * @param source  The source type to aggregate. May be null if an alternate collection is being used.
     * @param target  The class to use as the result type
     * @param options the aggregation options
     * @param <S>     the source type
     * @param <T>     the target type
     * @return the aggregation pipeline
     * @since 3.0
     */
    <S, T> Aggregation<T> aggregate(@Nullable Class<S> source, Class<T> target, AggregationOptions options);

    /**
     * Returns a new database-level aggregation: the pipeline runs without a source collection, as {@code {aggregate: 1}} does. Use it
     * for stages that don't read a collection, such as {@code $documents}. It runs on this datastore's database unless
     * {@link AggregationOptions#database(String)} names another, such as {@code admin} for {@code $currentOp}.
     *
     * @param target  the class to map the results to
     * @param options the aggregation options; {@link AggregationOptions#collection(String)} must not be set
     * @param <T>     the target type
     * @return the aggregation pipeline
     * @since 3.0
     */
    <T> Aggregation<T> aggregateDatabase(Class<T> target, AggregationOptions options);

    /**
     * Deletes the given entity (by @Id)
     *
     * @param <T>    the type to delete
     * @param entity the entity to delete
     * @return results of the deletion
     */
    <T> DeleteResult delete(T entity);

    /**
     * Deletes the given entity (by @Id), with the WriteConcern
     *
     * @param <T>     the type to delete
     * @param entity  the entity to delete
     * @param options the options to use when deleting
     * @return results of the delete
     * @since 1.3
     */
    <T> DeleteResult delete(T entity, DeleteOptions options);

    /**
     * Find instances of a type
     *
     * @param type the class to use for mapping the results
     * @param <T>  the type to query
     * @return the query
     */
    default <T> Query<T> find(Class<T> type) {
        return find(type, new FindOptions());
    }

    /**
     * Find instances of a type
     *
     * @param type    the class to use for mapping the results
     * @param options the options to apply to the query
     * @param <T>     the type to query
     * @return the query
     * @since 2.5
     */
    <T> Query<T> find(Class<T> type, FindOptions options);

    /**
     * Find instances of a type using a native query. This method is intended as an aid when copying queries from external sources such
     * as the shell or Compass whose structure is already in json form.
     *
     * @param type        the class to use for mapping the results
     * @param nativeQuery the full query structure to use for this Query
     * @param <T>         the type to query
     * @return the query
     * @morphia.experimental
     * @since 2.3
     */
    @MorphiaExperimental(Experiment.NATIVE_QUERIES)
    <T> Query<T> find(Class<T> type, Document nativeQuery);

    /**
     * Find instances of a type using a native query. This method is intended as an aid when copying queries from external sources such
     * as the shell or Compass whose structure is already in json form.
     *
     * @param <T>         the type to query
     * @param type        the class to use for mapping the results
     * @param nativeQuery the full query structure to use for this Query
     * @param options     the options to apply
     * @return the query
     * @morphia.experimental
     * @since 2.3
     */
    @MorphiaExperimental(Experiment.NATIVE_QUERIES)
    <T> Query<T> find(Class<T> type, Document nativeQuery, FindOptions options);

    /**
     * @param type the type look up
     * @param <T>  the class type
     * @return the collection mapped for this class
     * @morphia.internal
     * @hidden
     * @since 2.3
     */
    @MorphiaInternal
    <T> MongoCollection<T> getCollection(Class<T> type);

    /**
     * @return the MongoDatabase used by this DataStore
     * @morphia.internal
     * @hidden
     * @since 1.5
     */
    @MorphiaInternal
    MongoDatabase getDatabase();

    /**
     * Inserts an entity in to the mapped collection.
     *
     * @param entity the entity to insert
     * @param <T>    the type of the entity
     */
    default <T> void insert(T entity) {
        insert(entity, new InsertOneOptions());
    }

    /**
     * Inserts an entity in to the mapped collection.
     *
     * @param entity  the entity to insert
     * @param options the options to apply to the insert operation
     * @param <T>     the type of the entity
     * @since 2.0
     */
    <T> void insert(T entity, InsertOneOptions options);

    /**
     * Inserts a List of entities in to the mapped collection.
     * <p>
     * Entities going to the same collection are sent in one batch. Writes are ordered by default: each batch stops at the first
     * document the server rejects (a duplicate key, say), and no later batch is sent. Use
     * {@link InsertManyOptions#ordered(boolean) ordered(false)} to have every valid entity stored in one round trip. Ordering
     * applies within each collection, not across a list that spans collections.
     *
     * @param entities the entities to insert
     * @param <T>      the type of the entity
     * @throws MorphiaBulkWriteException if any entity wasn't stored. It lists the rejected entities and those never sent, by
     *                                   their position in {@code entities}, and both can be retried.
     * @since 2.0
     * @see #insert(List, InsertManyOptions)
     */
    default <T> void insert(List<T> entities) {
        insert(entities, new InsertManyOptions());
    }

    /**
     * Inserts entities in to the mapped collection.
     * <p>
     * Entities going to the same collection are sent in one batch. Writes are ordered by default: each batch stops at the first
     * document the server rejects (a duplicate key, say), and no later batch is sent. Use
     * {@link InsertManyOptions#ordered(boolean) ordered(false)} to have every valid entity stored in one round trip. Ordering
     * applies within each collection, not across a list that spans collections.
     *
     * @param entities the entities to insert
     * @param options  the options to apply to the insert operation
     * @param <T>      the type of the entity
     * @throws MorphiaBulkWriteException if any entity wasn't stored. It lists the rejected entities and those never sent, by
     *                                   their position in {@code entities}, and both can be retried.
     * @since 2.0
     */
    <T> void insert(List<T> entities, InsertManyOptions options);

    /**
     * Work as if you did an update with each field in the entity doing a $set; Only at the top level of the entity.
     *
     * @param entity the entity to merge back in to the database
     * @param <T>    the type of the entity
     * @return the new merged entity. NOTE: this is a database fetch, unless the write is unacknowledged, when the entity passed in is
     *         returned.
     * @throws MissingIdException                       if the entity has no ID
     * @throws dev.morphia.mapping.NotMappableException if the entity's class isn't mapped
     */
    <T> T merge(T entity);

    /**
     * Work as if you did an update with each field in the entity doing a $set; Only at the top level of the entity.
     *
     * @param entity  the entity to merge back in to the database
     * @param options the options to apply
     * @param <T>     the type of the entity
     * @return the new merged entity. NOTE: this is a database fetch, unless the write is unacknowledged, when the entity passed in is
     *         returned.
     * @throws MissingIdException                       if the entity has no ID
     * @throws dev.morphia.mapping.NotMappableException if the entity's class isn't mapped
     * @since 2.0
     */
    <T> T merge(T entity, InsertOneOptions options);

    /**
     * Returns a new query based on the example object
     *
     * @param example the example entity to use when creating the query
     * @param <T>     the type of the entity
     * @return the query
     */
    <T> Query<T> queryByExample(T example);

    /**
     * Refreshes an existing entity to its current state in the database. Essentially, any existing mapped state is replaced by the
     * latest persisted state while preserving the entity's reference and object identity.
     *
     * @param entity the entity to refresh
     * @param <T>    the entity type
     * @throws MissingIdException        if the entity has no ID
     * @throws DocumentNotFoundException if no document with the entity's ID exists
     * @since 2.0
     */
    <T> void refresh(T entity);

    /**
     * Replaces a document in the database. Unlike {@link #save(Object)}, the document must already exist unless
     * {@link ReplaceOptions#upsert(boolean)} is set.
     *
     * @param entity the entity to replace
     * @param <T>    the type of the entity
     * @return the replaced entity
     * @throws DocumentNotFoundException if no document matches the entity's ID (and shard key, if any) and upsert is not set
     * @throws VersionMismatchException  if the entity is versioned and its version does not match the stored document
     * @since 2.3
     */
    default <T> T replace(T entity) {
        return replace(entity, new ReplaceOptions());
    }

    /**
     * Replaces a document in the database. Unlike {@link #save(Object)}, the document must already exist unless
     * {@link ReplaceOptions#upsert(boolean)} is set.
     *
     * @param entity  the entity to replace
     * @param options the options to apply to the replace operation
     * @param <T>     the type of the entity
     * @return the replaced entity
     * @throws DocumentNotFoundException if no document matches the entity's ID (and shard key, if any) and upsert is not set
     * @throws VersionMismatchException  if the entity is versioned and its version does not match the stored document
     * @since 2.3
     */
    <T> T replace(T entity, ReplaceOptions options);

    /**
     * Replaces a list of documents in the database, one at a time and in order. Replacement stops at the first failure, leaving any
     * earlier entities already replaced.
     *
     * @param entities the entities to replace
     * @param <T>      the type of the entity
     * @return the replaced entities
     * @throws DocumentNotFoundException if no document matches an entity's ID (and shard key, if any) and upsert is not set
     * @throws VersionMismatchException  if an entity is versioned and its version does not match the stored document
     * @since 2.3
     */
    default <T> List<T> replace(List<T> entities) {
        return replace(entities, new ReplaceOptions());
    }

    /**
     * Replaces a list of documents in the database, one at a time and in order. Replacement stops at the first failure, leaving any
     * earlier entities already replaced.
     *
     * @param entities the entities to replace
     * @param <T>      the type of the entity
     * @param options  the options to apply to the replace operation
     * @return the replaced entities
     * @throws DocumentNotFoundException if no document matches an entity's ID (and shard key, if any) and upsert is not set
     * @throws VersionMismatchException  if an entity is versioned and its version does not match the stored document
     * @since 2.3
     */
    <T> List<T> replace(List<T> entities, ReplaceOptions options);

    /**
     * Saves the entities (Objects) and updates the @Id field
     * <p>
     * New entities going to the same collection are sent in one batch; entities that already have an id, or have a
     * {@code @Version} property, are saved one at a time after the batches. Writes are ordered by default and stop at the first
     * entity that fails, whether the server rejects it or its version conflicts. Use
     * {@link InsertManyOptions#ordered(boolean) ordered(false)} to save every entity that can be saved. Failures of
     * individually saved entities, such as a {@link com.mongodb.MongoWriteException} or a {@link VersionMismatchException}, are
     * reported through the {@link MorphiaBulkWriteException} rather than thrown directly.
     *
     * @param entities the entities to save
     * @param <T>      the type of the entity
     * @return the saved entities
     * @throws MorphiaBulkWriteException if any entity wasn't saved. It lists the rejected entities and those never sent, by
     *                                   their position in {@code entities}, and both can be retried.
     */
    default <T> List<T> save(List<T> entities) {
        return save(entities, new InsertManyOptions());
    }

    /**
     * Saves the entities (Objects) and updates the @Id field
     * <p>
     * New entities going to the same collection are sent in one batch; entities that already have an id, or have a
     * {@code @Version} property, are saved one at a time after the batches. Writes are ordered by default and stop at the first
     * entity that fails, whether the server rejects it or its version conflicts. Use
     * {@link InsertManyOptions#ordered(boolean) ordered(false)} to save every entity that can be saved. Failures of
     * individually saved entities, such as a {@link com.mongodb.MongoWriteException} or a {@link VersionMismatchException}, are
     * reported through the {@link MorphiaBulkWriteException} rather than thrown directly.
     *
     * @param entities the entities to save
     * @param <T>      the type of the entity
     * @param options  the options to apply to the save operation
     * @return the saved entities
     * @throws MorphiaBulkWriteException if any entity wasn't saved. It lists the rejected entities and those never sent, by
     *                                   their position in {@code entities}, and both can be retried.
     * @since 2.0
     */
    <T> List<T> save(List<T> entities, InsertManyOptions options);

    /**
     * Saves an entity (Object) and updates the @Id field
     *
     * @param entity the entity to save
     * @param <T>    the type of the entity
     * @return the saved entity
     */
    default <T> T save(T entity) {
        return save(entity, new InsertOneOptions());
    }

    /**
     * Saves an entity (Object) and updates the @Id field
     *
     * @param entity  the entity to save
     * @param options the options to apply to the save operation
     * @param <T>     the type of the entity
     * @return the saved entity
     */
    <T> T save(T entity, InsertOneOptions options);

    /**
     * Shards any collections with sharding definitions.
     *
     * @since 2.3
     */
    void shardCollections();

    /**
     * Runs the body with a new session on the server and closes the session when the body returns or throws. No transaction is
     * started: use this for a causally consistent session, such as reads that must see the session's own earlier writes. The body may
     * still start, commit and abort transactions on the session itself; one left open when the body ends is aborted when the session
     * closes. For a transaction that is started, committed and retried for you, use {@link #withTransaction(MorphiaTransaction)}.
     *
     * @param body the work to run with the session
     * @param <T>  the return type
     * @return the body's return value
     * @since 3.0
     */
    @Nullable
    <T> T withSession(Function<MorphiaSession, T> body);

    /**
     * Runs the body with a new session on the server and closes the session when the body returns or throws. No transaction is
     * started.
     *
     * @param options the session options to apply
     * @param body    the work to run with the session
     * @param <T>     the return type
     * @return the body's return value
     * @see #withSession(Function)
     * @since 3.0
     */
    @Nullable
    <T> T withSession(ClientSessionOptions options, Function<MorphiaSession, T> body);

    /**
     * Runs the body in a transaction on a new session, commits it when the body returns, and closes the session. An exception from the
     * body aborts the transaction and is rethrown.
     * <p>
     * The body can run more than once: when the server reports a transient transaction error, the whole body is retried in a new
     * transaction, for up to two minutes. Keep it free of side effects outside the database, such as sending a message, or make them safe
     * to repeat.
     *
     * @param transaction the transaction wrapper
     * @param <T>         the return type
     * @return the return value
     * @see MorphiaTransaction
     * @see #withSession(Function)
     * @since 2.0
     */
    @Nullable
    <T> T withTransaction(MorphiaTransaction<T> transaction);

    /**
     * Runs the body in a transaction on a new session created with the given options. The body can run more than once, so keep it safe
     * to repeat.
     *
     * @param <T>         the return type
     * @param options     the session options to apply
     * @param transaction the transaction wrapper
     * @return the return value
     * @see #withTransaction(MorphiaTransaction)
     * @since 2.0
     */
    @Nullable
    <T> T withTransaction(ClientSessionOptions options, MorphiaTransaction<T> transaction);

    /**
     * Opens a change stream on the collection mapped for a type. Each event's {@code fullDocument} and {@code fullDocumentBeforeChange}
     * are decoded as that type. The returned iterable takes the change stream's options (such as
     * {@link ChangeStreamIterable#fullDocument}, {@link ChangeStreamIterable#resumeAfter}, {@link ChangeStreamIterable#startAfter},
     * {@link ChangeStreamIterable#startAtOperationTime}, {@link ChangeStreamIterable#batchSize} and
     * {@link ChangeStreamIterable#maxAwaitTime}) before it is iterated, and its cursor gives the resume token of each event.
     * <p>
     * The stages, if any, run on the change events after the {@code $changeStream} stage, so their field names are those of the
     * events, such as {@code operationType} or {@code fullDocument.name}, and are sent as given. The server allows only some stages
     * there, such as {@code $match}, {@code $project}, {@code $addFields}, {@code $set}, {@code $unset}, {@code $replaceRoot},
     * {@code $replaceWith} and {@code $redact}.
     *
     * @param type     the type whose collection to watch
     * @param pipeline the stages to apply to the change events
     * @param <T>      the type of the watched documents
     * @return the change stream
     * @since 3.0
     */
    <T> ChangeStreamIterable<T> watch(Class<T> type, Stage... pipeline);
}

package dev.morphia.transactions;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mongodb.ClientSessionOptions;
import com.mongodb.MongoException;
import com.mongodb.ServerAddress;
import com.mongodb.TransactionOptions;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.ClientSession;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.TransactionBody;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.InsertManyResult;
import com.mongodb.client.result.InsertOneResult;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.internal.TimeoutContext;
import com.mongodb.internal.observability.micrometer.TransactionSpan;
import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;
import com.mongodb.session.ServerSession;

import dev.morphia.DeleteOptions;
import dev.morphia.InsertManyOptions;
import dev.morphia.InsertOneOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.MorphiaDatastore;
import dev.morphia.ReplaceOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.query.CountOptions;
import dev.morphia.query.FindAndDeleteOptions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import org.bson.BsonDocument;
import org.bson.BsonTimestamp;
import org.bson.Document;

/**
 * @hidden
 * @since 2.0
 * @morphia.internal
 */
@MorphiaInternal
public class SessionDatastore extends MorphiaDatastore implements MorphiaSession {

    private final ClientSession session;

    private TimeoutContext timeoutContext;

    // each entity written in the current transaction, with its version and id from before its first write in it
    private final Map<Object, Written> written = new IdentityHashMap<>();

    /**
     * Creates a new session.
     *
     * @param datastore the datastore
     * @param session   the client session
     */
    @SuppressFBWarnings("EI_EXPOSE_REP2")
    public SessionDatastore(MorphiaDatastore datastore, ClientSession session) {
        super(datastore);
        operations(new TransactionalOperations());
        this.session = session;
    }

    @Override
    @Nullable
    public ServerAddress getPinnedServerAddress() {
        return session.getPinnedServerAddress();
    }

    @Override
    public boolean hasActiveTransaction() {
        return session.hasActiveTransaction();
    }

    @Override
    protected boolean inTransaction() {
        return hasActiveTransaction();
    }

    @Override
    protected void recordWrite(EntityModel model, Object entity) {
        if (hasActiveTransaction()) {
            written.computeIfAbsent(entity, e -> new Written(model, e));
        }
    }

    /**
     * Puts back the version and id each entity had before the current transaction wrote it: the transaction aborted, so
     * nothing it wrote was stored.
     */
    private void restoreWrites() {
        written.values().forEach(Written::restore);
        written.clear();
    }

    /**
     * Restores the transaction's writes only if it's known to have aborted: a commit error may come after the commit
     * succeeded, unless it's labeled TransientTransactionError.
     */
    private void commitFailed(Throwable e) {
        if (e instanceof MongoException mongo && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
            restoreWrites();
        } else {
            written.clear();
        }
    }

    @Override
    public boolean notifyMessageSent() {
        return session.notifyMessageSent();
    }

    @Override
    public void notifyOperationInitiated(Object operation) {
        session.notifyOperationInitiated(operation);
    }

    @Override
    public TransactionOptions getTransactionOptions() {
        return session.getTransactionOptions();
    }

    @Override
    public void startTransaction() {
        session.startTransaction();
        // anything still recorded is from a transaction whose outcome is unknown, so it's left as is
        written.clear();
    }

    @Override
    public void startTransaction(TransactionOptions transactionOptions) {
        session.startTransaction(transactionOptions);
        written.clear();
    }

    @Override
    public void commitTransaction() {
        try {
            session.commitTransaction();
        } catch (RuntimeException e) {
            commitFailed(e);
            throw e;
        }
        written.clear();
    }

    @Override
    public void abortTransaction() {
        session.abortTransaction();
        restoreWrites();
    }

    @Override
    public <T> T withTransaction(TransactionBody<T> transactionBody) {
        return withTransaction(transactionBody, TransactionOptions.builder().build());
    }

    @Override
    public BsonTimestamp getSnapshotTimestamp() {
        return session.getSnapshotTimestamp();
    }

    @Override
    public <T> T withTransaction(TransactionBody<T> transactionBody, TransactionOptions options) {
        // whether any attempt started, and whether the last one's body finished, so a failure came from its commit
        boolean[] started = { false };
        boolean[] bodyDone = { false };
        T result;
        try {
            result = session.withTransaction(() -> {
                if (started[0]) {
                    // the driver reruns the body after a transient error; undo what the last attempt changed
                    restoreWrites();
                } else {
                    // anything still recorded is from a transaction whose outcome is unknown, so it's left as is
                    written.clear();
                    started[0] = true;
                }
                bodyDone[0] = false;
                T value = transactionBody.execute();
                bodyDone[0] = true;
                return value;
            }, options);
        } catch (RuntimeException | Error e) {
            if (!started[0]) {
                // the transaction didn't start, so any open one and its record are left alone
                throw e;
            }
            if (bodyDone[0]) {
                commitFailed(e);
            } else {
                // the driver aborts the transaction when the body throws
                restoreWrites();
            }
            throw e;
        }
        written.clear();
        return result;
    }

    /**
     * @return the session
     */
    @NonNull
    public ClientSession getSession() {
        return session;
    }

    @Override
    public Object getTransactionContext() {
        return session.getTransactionContext();
    }

    @Override
    public void setTransactionContext(ServerAddress serverAddress, Object o) {
        session.setTransactionContext(serverAddress, o);
    }

    @Override
    public void clearTransactionContext() {
        session.clearTransactionContext();
    }

    @Override
    public Object getOverloadRetryPolicyState() {
        return session.getOverloadRetryPolicyState();
    }

    @Override
    public TransactionSpan getTransactionSpan() {
        return session.getTransactionSpan();
    }

    @Override
    @Nullable
    public BsonDocument getRecoveryToken() {
        return session.getRecoveryToken();
    }

    @Override
    public void setRecoveryToken(BsonDocument recoveryToken) {
        session.setRecoveryToken(recoveryToken);
    }

    @Override
    public ClientSessionOptions getOptions() {
        return session.getOptions();
    }

    @Override
    public boolean isCausallyConsistent() {
        return session.isCausallyConsistent();
    }

    @Override
    public Object getOriginator() {
        return session.getOriginator();
    }

    @Override
    public ServerSession getServerSession() {
        return session.getServerSession();
    }

    @Override
    public BsonTimestamp getOperationTime() {
        return session.getOperationTime();
    }

    @Override
    public void advanceOperationTime(BsonTimestamp operationTime) {
        session.advanceOperationTime(operationTime);
    }

    @Override
    public void advanceClusterTime(BsonDocument clusterTime) {
        session.advanceClusterTime(clusterTime);
    }

    private class TransactionalOperations extends DatastoreOperations {
        @Override
        public <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline) {
            return (AggregateIterable<T>) collection.aggregate(session, pipeline);
        }

        @Override
        public <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline, Class<?> resultType) {
            return (AggregateIterable<T>) collection.aggregate(session, pipeline, resultType);
        }

        @Override
        public <T> ChangeStreamIterable<T> watch(MongoCollection<T> collection, List<Document> pipeline) {
            return collection.watch(session, pipeline);
        }

        @Override
        public <T> AggregateIterable<T> aggregate(MongoDatabase database, List<Document> pipeline, Class<T> resultType) {
            return database.aggregate(session, pipeline, resultType);
        }

        @Override
        public <T> long countDocuments(MongoCollection<T> collection, Document query, CountOptions options) {
            return collection.countDocuments(session, query, options);
        }

        @Override
        public <T> DeleteResult deleteMany(MongoCollection<T> collection, Document queryDocument, DeleteOptions options) {
            return collection.deleteMany(session, queryDocument, options);
        }

        @Override
        public <T> DeleteResult deleteOne(MongoCollection<T> collection, Document queryDocument, DeleteOptions options) {
            return collection.deleteOne(session, queryDocument, options);
        }

        @Override
        public <E> FindIterable<E> find(MongoCollection<E> collection, Document query) {
            return collection.find(session, query);
        }

        @Override
        public <T> T findOneAndDelete(MongoCollection<T> mongoCollection, Document queryDocument, FindAndDeleteOptions options) {
            return mongoCollection.findOneAndDelete(session, queryDocument, options);
        }

        @Override
        public <T> T findOneAndUpdate(MongoCollection<T> collection, Document query, Document update, ModifyOptions options) {
            return collection.findOneAndUpdate(session, query, update, options);
        }

        @Override
        public <T> InsertManyResult insertMany(MongoCollection<T> collection, List<T> list, InsertManyOptions options) {
            return collection.insertMany(session, list, options.driver());
        }

        @Override
        public <T> InsertOneResult insertOne(MongoCollection<T> collection, T entity, InsertOneOptions options) {
            return collection.insertOne(session, entity, options.driver());
        }

        @Override
        public <T> UpdateResult replaceOne(MongoCollection<T> collection, T entity, Document filter, ReplaceOptions options) {
            return collection.replaceOne(session, filter, entity, options);
        }

        @Override
        public Document runCommand(Document command) {
            return getMongoClient()
                    .getDatabase("admin")
                    .runCommand(session, command);
        }

        @Override
        public <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, Document updates,
                UpdateOptions options) {
            return collection.updateMany(session, query, updates, options);
        }

        @Override
        public <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options) {
            return collection.updateMany(session, query, updates, options);
        }

        @Override
        public <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, Document updates,
                UpdateOptions options) {
            return collection.updateOne(session, query, updates, options);
        }

        @Override
        public <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options) {
            return collection.updateOne(session, query, updates, options);
        }
    }

    @Override
    public void setSnapshotTimestamp(BsonTimestamp bsonTimestamp) {
        session.setSnapshotTimestamp(bsonTimestamp);
    }

    @Override
    public BsonDocument getClusterTime() {
        return session.getClusterTime();
    }

    @Override
    public TimeoutContext getTimeoutContext() {
        return timeoutContext;
    }

    public void setTimeoutContext(TimeoutContext timeoutContext) {
        this.timeoutContext = timeoutContext;
    }

    @Override
    public void close() {
        boolean aborting = session.hasActiveTransaction();
        session.close();
        if (aborting) {
            restoreWrites();
        }
    }

    private record Written(Object entity, @Nullable PropertyModel versionProperty, @Nullable Object version,
            @Nullable PropertyModel idProperty, boolean hadNullId) {
        Written(EntityModel model, Object entity) {
            this(entity, model.getVersionProperty(), version(model, entity), model.getIdProperty(),
                    model.getIdProperty() != null && model.getIdProperty().getValue(entity) == null);
        }

        @Nullable
        private static Object version(EntityModel model, Object entity) {
            PropertyModel versionProperty = model.getVersionProperty();
            return versionProperty != null ? versionProperty.getValue(entity) : null;
        }

        void restore() {
            if (versionProperty != null) {
                versionProperty.setValue(entity, version);
            }
            if (hadNullId) {
                idProperty.setValue(entity, null);
            }
        }
    }
}

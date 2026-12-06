package dev.morphia.transactions;

import com.mongodb.lang.Nullable;

/**
 * Defines the functional interface for executing statements within a transaction. Care should be take to use only the session reference
 * passed rather than any direct reference to another Datastore.
 * <p>
 * The body can run more than once: when the server reports a transient transaction error, the whole body is retried in a new
 * transaction, for up to two minutes. Keep it free of side effects outside the database, such as sending a message, or make them safe
 * to repeat.
 *
 * @param <T> the type of the body's result
 */
public interface MorphiaTransaction<T> {
    /**
     * Executes the transaction body
     *
     * @param session the session to use
     * @return any result from the transaction
     */
    @Nullable
    T execute(MorphiaSession session);
}

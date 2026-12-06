package dev.morphia.query;

import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.lang.Nullable;

import dev.morphia.DeleteOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.updates.UpdateOperator;

/**
 * @param <T> The java type to query against
 */
@SuppressWarnings("removal")
public interface Query<T> {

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

    /**
     * Runs this query's find and every operation on it against the named collection instead of the entity's.
     *
     * @param collection the collection name
     * @return this
     * @since 3.0
     */
    Query<T> collection(String collection);

    /**
     * Starts a find with this query's filters. Configure the find with its setters, then iterate it. Each call starts a new
     * find with default options.
     *
     * @return the find
     * @since 3.0
     */
    Find<T> find();
}

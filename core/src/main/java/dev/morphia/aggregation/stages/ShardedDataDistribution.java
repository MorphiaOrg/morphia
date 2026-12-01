package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Returns the size of the data, and the number of owned and orphaned documents, that each shard holds for each sharded collection.
 * The stage runs only on a {@code mongos} and must be the first stage of a database-level aggregation ({@code aggregate: 1}) run
 * against the {@code admin} database rather than one run against a collection.
 *
 * @aggregation.stage $shardedDataDistribution
 * @mongodb.server.release 6.0.3
 * @since 3.0
 */
public class ShardedDataDistribution extends Stage {
    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ShardedDataDistribution() {
        super("$shardedDataDistribution");
    }

    /**
     * Creates a new stage that returns the data distribution of the cluster's sharded collections.
     *
     * @return the new stage
     * @aggregation.stage $shardedDataDistribution
     * @mongodb.server.release 6.0.3
     * @since 3.0
     */
    public static ShardedDataDistribution shardedDataDistribution() {
        return new ShardedDataDistribution();
    }
}

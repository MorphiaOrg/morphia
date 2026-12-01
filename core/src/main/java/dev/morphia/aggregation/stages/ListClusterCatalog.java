package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Lists the collections and views of a cluster, with their options, indexes and sharding details. The stage must be the first
 * stage of a database-level aggregation ({@code aggregate: 1}): run against the {@code admin} database it lists every collection
 * in the cluster, and run against any other database it lists that database's collections.
 *
 * @aggregation.stage $listClusterCatalog
 * @mongodb.server.release 8.0.10
 * @since 3.0
 */
public class ListClusterCatalog extends Stage {
    private boolean shards;
    private boolean balancingConfiguration;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ListClusterCatalog() {
        super("$listClusterCatalog");
    }

    /**
     * Creates a new stage
     *
     * @return the new stage
     * @aggregation.stage $listClusterCatalog
     * @mongodb.server.release 8.0.10
     * @since 3.0
     */
    public static ListClusterCatalog listClusterCatalog() {
        return new ListClusterCatalog();
    }

    /**
     * Adds a {@code shards} field listing the shards each collection's data lives on.
     *
     * @param shards true to include the shards
     * @return this
     */
    public ListClusterCatalog shards(boolean shards) {
        this.shards = shards;
        return this;
    }

    /**
     * Adds the balancing fields ({@code balancingEnabled}, {@code balancingEnabledReason}, {@code autoMergingEnabled} and
     * {@code chunkSize}) to each sharded collection.
     *
     * @param balancingConfiguration true to include the balancing configuration
     * @return this
     */
    public ListClusterCatalog balancingConfiguration(boolean balancingConfiguration) {
        this.balancingConfiguration = balancingConfiguration;
        return this;
    }

    /**
     * @return true if the shards are included
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public boolean shards() {
        return shards;
    }

    /**
     * @return true if the balancing configuration is included
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public boolean balancingConfiguration() {
        return balancingConfiguration;
    }
}

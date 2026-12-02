package dev.morphia.aggregation.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Lists the queries sampled for shard key analysis (see the {@code configureQueryAnalyzer} command). The stage must be the first
 * stage of a database-level aggregation ({@code aggregate: 1}) run against the {@code admin} database, on a replica set or a
 * sharded cluster.
 *
 * @aggregation.stage $listSampledQueries
 * @mongodb.server.release 7.0
 * @since 3.0
 */
public class ListSampledQueries extends Stage {
    @Nullable
    private String namespace;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ListSampledQueries() {
        super("$listSampledQueries");
    }

    /**
     * Creates a new stage. With no namespace set, the stage lists the sampled queries of every collection.
     *
     * @return the new stage
     * @aggregation.stage $listSampledQueries
     * @mongodb.server.release 7.0
     * @since 3.0
     */
    public static ListSampledQueries listSampledQueries() {
        return new ListSampledQueries();
    }

    /**
     * Lists only the sampled queries of one collection.
     *
     * @param namespace the collection's namespace, {@code <database>.<collection>}
     * @return this
     */
    public ListSampledQueries namespace(String namespace) {
        this.namespace = namespace;
        return this;
    }

    /**
     * @return the namespace whose sampled queries are listed, or null for every collection
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String namespace() {
        return namespace;
    }
}

package dev.morphia.aggregation.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.AggregationException;
import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.sofia.Sofia;

/**
 * Lists the Atlas Search and Atlas Vector Search indexes of the collection the aggregation runs against. Only MongoDB Atlas and
 * deployments with search enabled (such as an Atlas CLI local deployment) support it; other servers reject the stage.
 *
 * @aggregation.stage $listSearchIndexes
 * @mongodb.server.release 7.0
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.ATLAS_SEARCH)
public class ListSearchIndexes extends Stage {
    @Nullable
    private String id;
    @Nullable
    private String name;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ListSearchIndexes() {
        super("$listSearchIndexes");
    }

    /**
     * Creates a new stage. With neither an id nor a name set, the stage lists every search index of the collection.
     *
     * @return the new stage
     * @aggregation.stage $listSearchIndexes
     * @mongodb.server.release 7.0
     * @since 3.0
     */
    public static ListSearchIndexes listSearchIndexes() {
        return new ListSearchIndexes();
    }

    /**
     * Lists only the index with this id. This option can not be combined with {@link #name(String)}.
     *
     * @param id the index id
     * @return this
     * @throws AggregationException if a name was already set
     */
    public ListSearchIndexes id(String id) {
        if (name != null) {
            throw new AggregationException(Sofia.conflictingStageOptions(stageName(), "id", "name"));
        }
        this.id = id;
        return this;
    }

    /**
     * Lists only the index with this name. This option can not be combined with {@link #id(String)}.
     *
     * @param name the index name
     * @return this
     * @throws AggregationException if an id was already set
     */
    public ListSearchIndexes name(String name) {
        if (id != null) {
            throw new AggregationException(Sofia.conflictingStageOptions(stageName(), "name", "id"));
        }
        this.name = name;
        return this;
    }

    /**
     * @return the index id, if any
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String id() {
        return id;
    }

    /**
     * @return the index name, if any
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String name() {
        return name;
    }
}

package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Returns the query settings added with the {@code setQuerySettings} command. The stage must be the first stage of a database-level
 * aggregation ({@code aggregate: 1}) rather than one run against a collection.
 *
 * @aggregation.stage $querySettings
 * @mongodb.server.release 8.0
 * @since 3.0
 */
public class QuerySettings extends Stage {
    private boolean showDebugQueryShape;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected QuerySettings() {
        super("$querySettings");
    }

    /**
     * Creates a new stage that returns the query settings of the deployment.
     *
     * @return the new stage
     * @aggregation.stage $querySettings
     * @mongodb.server.release 8.0
     * @since 3.0
     */
    public static QuerySettings querySettings() {
        return new QuerySettings();
    }

    /**
     * Sets whether each returned document includes a {@code debugQueryShape} document describing the query shape the settings apply
     * to. Defaults to false.
     *
     * @param showDebugQueryShape true to include the debug query shape
     * @return this
     */
    public QuerySettings showDebugQueryShape(boolean showDebugQueryShape) {
        this.showDebugQueryShape = showDebugQueryShape;
        return this;
    }

    /**
     * @return true if the debug query shape is included
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public boolean showDebugQueryShape() {
        return showDebugQueryShape;
    }
}

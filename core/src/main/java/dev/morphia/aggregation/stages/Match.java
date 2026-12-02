package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.query.filters.Filter;

/**
 * Passes only the documents that match the given filters to the next stage in the pipeline.
 *
 * @aggregation.stage $match
 */
public class Match extends Stage {
    private final Filter[] filters;

    /**
     * @param filters the filters to match on
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected Match(Filter... filters) {
        super("$match");
        this.filters = filters;
    }

    /**
     * Creates the new stage using the filters for matching
     *
     * @param filters the filters to apply
     * @return this
     * @since 2.2
     * @aggregation.stage $match
     */
    public static Match match(Filter... filters) {
        return new Match(filters);
    }

    /**
     * @return the filters
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Filter[] getFilters() {
        return filters;
    }
}

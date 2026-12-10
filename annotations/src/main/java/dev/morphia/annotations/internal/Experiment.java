package dev.morphia.annotations.internal;

/**
 * The experimental features that elements marked with {@link MorphiaExperimental} belong to. A feature graduates as a unit: removing
 * its constant here makes the compiler flag every element still marked with it.
 *
 * @since 3.0
 */
public enum Experiment {
    /**
     * Array literals in aggregation expressions that accept arbitrary values and resolve them when the expression is encoded:
     * {@code ArrayExpressions.array(Object...)}.
     */
    ARRAY_LITERALS,

    /**
     * Aggregation stages that need MongoDB Search, on Atlas or on self-managed search nodes, such as {@code $vectorSearch} and
     * {@code $listSearchIndexes}.
     */
    ATLAS_SEARCH,

    /**
     * Writing several inserts, updates, replacements and deletes, possibly across collections, in a single bulk write.
     */
    BULK_WRITE,

    /**
     * Creating entities through their constructors, with parameters named by {@code @Name}.
     */
    CONSTRUCTOR_MAPPING,

    /**
     * Generated criteria classes and the property paths they return: {@code PropertyPath} and the {@code *Criteria} classes the
     * critter annotation processor writes.
     */
    CRITERIA,

    /**
     * Scoring documents and combining the results of several pipelines: {@code $score}, {@code $scoreFusion} and {@code $rankFusion},
     * with their score normalization and score metadata.
     */
    HYBRID_SCORING,

    /**
     * Queries given as raw query documents, for example copied from the shell or Compass: {@code Datastore.find(Class, Document)} and
     * its {@code FindOptions} overload.
     */
    NATIVE_QUERIES,

    /**
     * Options for creating time series collections: {@code @TimeSeriesOptions}.
     */
    TIME_SERIES
}

package dev.morphia.aggregation.expressions;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;

/**
 * Keywords for use with the $meta aggregation expression.
 *
 * @since 3.0
 */
public enum MetadataKeyword {
    /** The text search score */
    TEXTSCORE("textScore"),
    /** The index key */
    INDEXKEY("indexKey"),
    /**
     * The score a {@code $score}, {@code $rankFusion} or {@code $scoreFusion} stage computed
     *
     * @mongodb.server.release 8.2
     * @morphia.experimental
     */
    @MorphiaExperimental(Experiment.HYBRID_SCORING)
    SCORE("score"),
    /**
     * The score details a scoring stage computed when asked to with {@code scoreDetails}
     *
     * @mongodb.server.release 8.2
     * @morphia.experimental
     */
    @MorphiaExperimental(Experiment.HYBRID_SCORING)
    SCOREDETAILS("scoreDetails");

    private final String keyword;

    MetadataKeyword(String keyword) {
        this.keyword = keyword;
    }

    /**
     * @return the keyword string value
     */
    public String keyword() {
        return keyword;
    }
}

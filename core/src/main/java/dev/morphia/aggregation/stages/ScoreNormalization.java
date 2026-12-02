package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;

/**
 * How {@code $score} and {@code $scoreFusion} normalize scores before weighting or combining them.
 *
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.HYBRID_SCORING)
public enum ScoreNormalization {
    /**
     * Leaves scores as they are.
     */
    NONE("none"),
    /**
     * Applies the sigmoid function, {@code 1 / (1 + e^-x)}, to each score.
     */
    SIGMOID("sigmoid"),
    /**
     * Scales each score to the range [0, 1] with {@code (s - min) / (max - min)} over the scores of all documents.
     */
    MIN_MAX_SCALER("minMaxScaler");

    private final String value;

    ScoreNormalization(String value) {
        this.value = value;
    }

    /**
     * @return the server's name for this normalization
     */
    public String value() {
        return value;
    }
}

package dev.morphia.aggregation.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Computes a score for each document from an expression and stores it in the document's {@code score} metadata. Documents pass
 * through unchanged otherwise.
 *
 * @aggregation.stage $score
 * @mongodb.server.release 8.2
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.HYBRID_SCORING)
public class Score extends Stage {
    private final Expression score;
    @Nullable
    private ScoreNormalization normalization;
    @Nullable
    private Double weight;
    @Nullable
    private Boolean scoreDetails;

    /**
     * @param score the score expression
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected Score(Expression score) {
        super("$score");
        this.score = score;
    }

    /**
     * Creates a stage that scores each document with the given expression. The expression must evaluate to a number.
     *
     * @param score the expression that computes each document's score
     * @return the new stage
     * @aggregation.stage $score
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static Score score(Object score) {
        return new Score(wrap(score));
    }

    /**
     * Sets how the score is normalized before the weight is applied. The server's default is {@link ScoreNormalization#NONE}.
     *
     * @param normalization the normalization
     * @return this
     */
    public Score normalization(ScoreNormalization normalization) {
        this.normalization = normalization;
        return this;
    }

    /**
     * Sets the weight the score is multiplied by after normalization. The server rejects weights outside the range [0, 1].
     *
     * @param weight the weight
     * @return this
     */
    public Score weight(double weight) {
        this.weight = weight;
        return this;
    }

    /**
     * Sets whether the stage computes the {@code scoreDetails} metadata for each document. The server's default is {@code false}.
     *
     * @param scoreDetails true to compute the details
     * @return this
     */
    public Score scoreDetails(boolean scoreDetails) {
        this.scoreDetails = scoreDetails;
        return this;
    }

    /**
     * @return the score expression
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Expression score() {
        return score;
    }

    /**
     * @return the normalization
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public ScoreNormalization normalization() {
        return normalization;
    }

    /**
     * @return the weight
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Double weight() {
        return weight;
    }

    /**
     * @return whether to compute score details
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Boolean scoreDetails() {
        return scoreDetails;
    }
}

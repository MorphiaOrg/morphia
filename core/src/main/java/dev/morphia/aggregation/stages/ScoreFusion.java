package dev.morphia.aggregation.stages;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.expressions.impls.Expression;
import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;

import static dev.morphia.aggregation.expressions.Expressions.wrap;

/**
 * Runs several named input pipelines against the collection and combines the scores they give each document. Each document appears
 * once in the output, ordered by its combined score, which is stored in its {@code score} metadata.
 * <p>
 * Each input pipeline may only select and order documents ({@code $match}, {@code $search}, {@code $vectorSearch}, {@code $geoNear},
 * {@code $sort}, {@code $skip}, {@code $limit}), and must be scored: it either begins with {@code $search}, {@code $vectorSearch} or a
 * text search {@code $match}, or contains a {@code $score} stage.
 *
 * @aggregation.stage $scoreFusion
 * @mongodb.server.release 8.2
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.HYBRID_SCORING)
public class ScoreFusion extends Stage {
    private final ScoreNormalization normalization;
    private final Map<String, List<Stage>> pipelines = new LinkedHashMap<>();
    private final Map<String, Double> weights = new LinkedHashMap<>();
    @Nullable
    private Expression expression;
    @Nullable
    private Boolean scoreDetails;

    /**
     * @param normalization how input scores are normalized
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ScoreFusion(ScoreNormalization normalization) {
        super("$scoreFusion");
        this.normalization = normalization;
    }

    /**
     * Creates a new $scoreFusion stage. Add its input pipelines with {@link #pipeline(String, Stage...)}. Without
     * {@link #expression(Object)}, the stage combines the input scores by averaging them.
     *
     * @param normalization how each input pipeline's scores are normalized before they are combined
     * @return the new stage
     * @aggregation.stage $scoreFusion
     * @mongodb.server.release 8.2
     * @since 3.0
     */
    public static ScoreFusion scoreFusion(ScoreNormalization normalization) {
        return new ScoreFusion(normalization);
    }

    /**
     * Adds a named input pipeline, replacing any earlier one of the same name. The server rejects names that are empty, start with
     * {@code $}, or contain {@code .} or a null character.
     *
     * @param name   the pipeline's name
     * @param stages the pipeline's stages
     * @return this
     */
    public ScoreFusion pipeline(String name, Stage... stages) {
        pipelines.put(name, List.of(stages));
        return this;
    }

    /**
     * Sets the weight of a named input pipeline's scores when they are averaged. The server rejects negative weights, and weights
     * combined with {@link #expression(Object)}. A pipeline without a weight has a weight of 1.
     *
     * @param name   the pipeline's name
     * @param weight the weight
     * @return this
     */
    public ScoreFusion weight(String name, double weight) {
        weights.put(name, weight);
        return this;
    }

    /**
     * Combines the input scores with an arithmetic expression instead of averaging them. The expression refers to each input
     * pipeline's score as a variable named after the pipeline, e.g. {@code "$$searchOne"}.
     *
     * @param expression the expression combining the input scores
     * @return this
     */
    public ScoreFusion expression(Object expression) {
        this.expression = wrap(expression);
        return this;
    }

    /**
     * Sets whether the stage computes the {@code scoreDetails} metadata for each document. The server's default is {@code false}.
     *
     * @param scoreDetails true to compute the details
     * @return this
     */
    public ScoreFusion scoreDetails(boolean scoreDetails) {
        this.scoreDetails = scoreDetails;
        return this;
    }

    /**
     * @return the normalization
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public ScoreNormalization normalization() {
        return normalization;
    }

    /**
     * @return the input pipelines by name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Map<String, List<Stage>> pipelines() {
        return pipelines;
    }

    /**
     * @return the weights by pipeline name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Map<String, Double> weights() {
        return weights;
    }

    /**
     * @return the combination expression
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Expression expression() {
        return expression;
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

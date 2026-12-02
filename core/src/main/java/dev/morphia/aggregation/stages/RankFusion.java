package dev.morphia.aggregation.stages;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Runs several named input pipelines against the collection and combines their ranked results with reciprocal rank fusion. Each
 * document appears once in the output, ordered by its fused score, which is stored in its {@code score} metadata.
 * <p>
 * Each input pipeline may only select and order documents ({@code $match}, {@code $search}, {@code $vectorSearch}, {@code $sample},
 * {@code $geoNear}, {@code $sort}, {@code $skip}, {@code $limit}), and must be ranked: it either begins with {@code $search},
 * {@code $vectorSearch} or {@code $geoNear}, or contains a {@code $sort}.
 *
 * <p>
 * Self-managed 8.0 servers only run the stage with a feature flag enabled; later releases run it by default.
 *
 * @aggregation.stage $rankFusion
 * @mongodb.server.release 8.0
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.HYBRID_SCORING)
public class RankFusion extends Stage {
    private final Map<String, List<Stage>> pipelines = new LinkedHashMap<>();
    private final Map<String, Double> weights = new LinkedHashMap<>();
    @Nullable
    private Boolean scoreDetails;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected RankFusion() {
        super("$rankFusion");
    }

    /**
     * Creates a new $rankFusion stage. Add its input pipelines with {@link #pipeline(String, Stage...)}.
     *
     * @return the new stage
     * @aggregation.stage $rankFusion
     * @mongodb.server.release 8.0
     * @since 3.0
     */
    public static RankFusion rankFusion() {
        return new RankFusion();
    }

    /**
     * Adds a named input pipeline, replacing any earlier one of the same name. The server rejects names that are empty, start with
     * {@code $}, or contain {@code .} or a null character.
     *
     * @param name   the pipeline's name
     * @param stages the pipeline's stages
     * @return this
     */
    public RankFusion pipeline(String name, Stage... stages) {
        pipelines.put(name, List.of(stages));
        return this;
    }

    /**
     * Sets the weight of a named input pipeline's ranks. The server rejects negative weights; a pipeline without one has a weight of 1.
     *
     * @param name   the pipeline's name
     * @param weight the weight
     * @return this
     */
    public RankFusion weight(String name, double weight) {
        weights.put(name, weight);
        return this;
    }

    /**
     * Sets whether the stage computes the {@code scoreDetails} metadata for each document. The server's default is {@code false}.
     *
     * @param scoreDetails true to compute the details
     * @return this
     */
    public RankFusion scoreDetails(boolean scoreDetails) {
        this.scoreDetails = scoreDetails;
        return this;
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

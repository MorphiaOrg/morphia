package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Base type for stages.
 * <p>
 * Like filters, stages are single-use and not thread-safe: pass each stage to exactly one pipeline, and build a new one for each
 * use. A stage that holds filters, such as {@code $match}, has its filters mapped for the entity of the aggregation it is added
 * to.
 */
public abstract class Stage {
    private final String stageName;

    /**
     * @param stageName the stage name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected Stage(String stageName) {
        this.stageName = stageName;
    }

    /**
     * The name of the stage.
     *
     * @return the name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public String stageName() {
        return stageName;
    }
}

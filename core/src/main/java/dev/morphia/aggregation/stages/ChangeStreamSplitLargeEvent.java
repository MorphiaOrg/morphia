package dev.morphia.aggregation.stages;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Splits change events that exceed 16 MB into fragments small enough to return. Each fragment holds some of the event's top-level
 * fields and a {@code splitEvent} document with the fragment's number and the total number of fragments. The stage can be used only
 * in a {@link ChangeStream $changeStream} pipeline, and must be its last stage.
 *
 * @aggregation.stage $changeStreamSplitLargeEvent
 * @mongodb.server.release 7.0
 * @since 3.0
 */
public class ChangeStreamSplitLargeEvent extends Stage {
    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ChangeStreamSplitLargeEvent() {
        super("$changeStreamSplitLargeEvent");
    }

    /**
     * Creates a new stage that splits change events larger than 16 MB into fragments.
     *
     * @return the new stage
     * @aggregation.stage $changeStreamSplitLargeEvent
     * @mongodb.server.release 7.0
     * @since 3.0
     */
    public static ChangeStreamSplitLargeEvent changeStreamSplitLargeEvent() {
        return new ChangeStreamSplitLargeEvent();
    }
}

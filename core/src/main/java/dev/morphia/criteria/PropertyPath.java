package dev.morphia.criteria;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;

/**
 * A position in a document, as the dotted field name MongoDB uses for it. Generated criteria classes return these; {@link #path()}
 * gives the name to pass wherever Morphia takes a field name.
 *
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.CRITERIA)
public class PropertyPath {
    private final String path;

    /**
     * @param path the dotted path; null or empty for the document root
     */
    public PropertyPath(@Nullable String path) {
        this.path = path == null ? "" : path;
    }

    /**
     * @return the dotted path, in stored names; empty at the document root
     */
    public final String path() {
        return path;
    }

    /**
     * @return {@link #path()}
     */
    @Override
    public final String toString() {
        return path;
    }

    /**
     * Extends this path by one segment.
     *
     * @param segment the segment to add
     * @return the segment itself at the document root, otherwise this path, a dot and the segment
     */
    protected final String child(String segment) {
        return path.isEmpty() ? segment : path + "." + segment;
    }
}

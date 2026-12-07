package dev.morphia.criteria;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;

/**
 * The path to a map, which is stored as a document whose field names are the map's keys.
 *
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.CRITERIA)
public class MapPropertyPath extends PropertyPath {
    /**
     * @param path the dotted path to the map
     */
    public MapPropertyPath(String path) {
        super(path);
    }

    /**
     * @param key the key as it is stored; not empty, without a dot or a null character, and not starting with {@code $}
     * @return the path to that key's value, {@code path.key}
     */
    public PropertyPath key(String key) {
        if (key.isEmpty() || key.contains(".") || key.indexOf('\0') >= 0 || key.startsWith("$")) {
            throw new IllegalArgumentException(
                    "A map key in a path can't be empty, contain '.' or a null character, or start with '$': '" + key + "'");
        }
        return new PropertyPath(child(key));
    }
}

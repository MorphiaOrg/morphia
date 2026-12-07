package dev.morphia.criteria;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;

/**
 * The path to an array, with the steps that address its elements.
 *
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.CRITERIA)
public class ListPropertyPath extends PropertyPath {
    /**
     * @param path the dotted path to the array
     */
    public ListPropertyPath(String path) {
        super(path);
    }

    /**
     * @param index the element's position, from zero
     * @return the path to that element, {@code path.index}
     */
    public PropertyPath at(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("An array index can't be negative: " + index);
        }
        return new PropertyPath(child(String.valueOf(index)));
    }

    /**
     * @return the path to the first element the query matched, {@code path.$}
     */
    public PropertyPath matched() {
        return new PropertyPath(child("$"));
    }

    /**
     * @return the path to every element, {@code path.$[]}
     */
    public PropertyPath each() {
        return new PropertyPath(child("$[]"));
    }

    /**
     * @param identifier the name of an array filter: a lowercase letter followed by letters and digits
     * @return the path to the elements that array filter matches, {@code path.$[identifier]}
     */
    public PropertyPath filtered(String identifier) {
        if (!identifier.matches("[a-z][a-zA-Z0-9]*")) {
            throw new IllegalArgumentException(
                    "An array filter identifier is a lowercase letter followed by letters and digits: '" + identifier + "'");
        }
        return new PropertyPath(child("$[" + identifier + "]"));
    }
}

package dev.morphia.critter.criteria.fixtures;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.IdField;

/**
 * Its id is named by {@code @IdField}, which names a field: under method discovery it names no property.
 */
@Entity
@IdField("legacyKey")
public class Keyed {
    private String legacyKey;
    private String label;
}

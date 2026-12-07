package dev.morphia.critter.criteria.fixtures;

import dev.morphia.annotations.Entity;

/**
 * Extends a generic class without type arguments, above which a type argument is fixed.
 */
@Entity
@SuppressWarnings("rawtypes")
public class RawMidBox extends MidBox {
}

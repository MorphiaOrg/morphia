package dev.morphia.mapping;

/**
 * Determines how the properties of a mapped type are discovered.
 *
 * @see dev.morphia.config.MorphiaConfig#propertyDiscovery()
 */
public enum PropertyDiscovery {
    /**
     * Maps the type's fields. Annotations are read from the fields, and values are read and written directly to them.
     */
    FIELDS,
    /**
     * Maps the type's getter/setter pairs. Annotations are read from the getter and setter, and values are read and
     * written through them.
     */
    METHODS
}

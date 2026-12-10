package dev.morphia.critter.criteria.fixtures;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Property;

/**
 * Redeclares a superclass's property: a mapping error as fields, the subclass's accessors win as methods.
 */
@Entity
public class Shadowing extends ShadowBase {
    private String label;

    @Override
    @Property("l")
    public String getLabel() {
        return label;
    }

    @Override
    public void setLabel(String label) {
        this.label = label;
    }
}

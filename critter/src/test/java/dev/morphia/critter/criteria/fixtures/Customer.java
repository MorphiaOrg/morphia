package dev.morphia.critter.criteria.fixtures;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

@Entity
public class Customer {
    @Id
    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

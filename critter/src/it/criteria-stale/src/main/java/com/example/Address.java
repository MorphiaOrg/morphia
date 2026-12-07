package com.example;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Property;

@Entity
public class Address {
    @Property("c")
    private String city;
}

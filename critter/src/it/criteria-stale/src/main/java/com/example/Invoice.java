package com.example;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

import org.bson.types.ObjectId;

@Entity
public class Invoice {
    @Id
    private ObjectId id;
    private String customerName;
    private Address billing;
}

package com.example;

import java.util.List;
import java.util.Map;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

import org.bson.types.ObjectId;

@Entity
public class Invoice {
    @Id
    private ObjectId id;
    private String customerName;
    private Address billing;
    private List<Address> addresses;
    private Map<String, Address> sites;
}

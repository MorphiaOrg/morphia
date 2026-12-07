package com.example;

import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

@Entity
public class Legacy {
    @Id
    private String id;
    private List<Invoice> invoices;
}

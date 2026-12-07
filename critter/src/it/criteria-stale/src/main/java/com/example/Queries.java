package com.example;

public class Queries {
    // Invoice has no such property: the build must fail here
    static final String CUSTOMER = InvoiceCriteria.customer().path();
}

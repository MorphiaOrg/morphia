package com.example;

public class Queries {
    static final String CITY = InvoiceCriteria.billing().city().path();
    static final String FIRST_CITY = InvoiceCriteria.addresses().at(0).city().path();
    static final String HQ_CITY = InvoiceCriteria.sites().key("hq").city().path();
}

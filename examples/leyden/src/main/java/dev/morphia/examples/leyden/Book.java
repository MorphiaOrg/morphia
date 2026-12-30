package dev.morphia.examples.leyden;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

@Entity
public class Book {
    @Id
    String id;
    String title;
    int year;
}

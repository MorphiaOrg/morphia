package dev.morphia.critter.criteria.fixtures;

import java.util.List;

public class Box<T> {
    private T value;
    private List<T> items;

    public T getValue() {
        return value;
    }

    public void setValue(T value) {
        this.value = value;
    }

    public List<T> getItems() {
        return items;
    }

    public void setItems(List<T> items) {
        this.items = items;
    }
}

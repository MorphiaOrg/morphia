package dev.morphia.critter.criteria.fixtures;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Property;

@Entity
public class Line {
    @Property("q")
    private int quantity;
    private String stockCode;

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    @Property("sku")
    public String getStockCode() {
        return stockCode;
    }

    // on both accessors: the mappers let the setter's win
    @Property("stock")
    public void setStockCode(String stockCode) {
        this.stockCode = stockCode;
    }
}

package dev.morphia.critter.criteria.fixtures;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Reference;
import dev.morphia.annotations.Transient;
import dev.morphia.annotations.Version;

import org.bson.types.ObjectId;

/**
 * One property of each kind the criteria processor distinguishes, as fields and as accessors.
 */
@Entity
public class Order {
    @Id
    private ObjectId id;
    @Property("cust")
    private String customerName;
    @Reference
    private Customer customer;
    @Version
    private long version;
    private transient int cached;
    @Transient
    private String scratch;
    private Line primary;
    private List<Line> lines;
    private Set<Line> lineSet;
    private Line[] lineArray;
    private Map<String, Line> linesByKey;
    private List<String> tags;
    private Map<String, Integer> counts;
    @Property(concreteClass = ArrayList.class)
    private List<Line> concreteLines;
    private String path;

    @Id
    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    @Reference
    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public Line getPrimary() {
        return primary;
    }

    public void setPrimary(Line primary) {
        this.primary = primary;
    }

    public List<Line> getLines() {
        return lines;
    }

    public void setLines(List<Line> lines) {
        this.lines = lines;
    }

    public Map<String, Line> getLinesByKey() {
        return linesByKey;
    }

    public void setLinesByKey(Map<String, Line> linesByKey) {
        this.linesByKey = linesByKey;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }
}

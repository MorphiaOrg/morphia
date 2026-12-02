package dev.morphia.test.atlas.models;

import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Property;

import org.bson.types.ObjectId;

/**
 * A movie with a renamed filter field, so vector search tests can check that Morphia maps filter field names.
 */
@Entity("films")
public class Film {
    @Id
    private ObjectId id;
    private String title;
    @Property("release_year")
    private int year;
    @Property("plot_embedding")
    private List<Double> plotEmbedding;

    public Film() {
    }

    public Film(String title, int year, List<Double> plotEmbedding) {
        this.title = title;
        this.year = year;
        this.plotEmbedding = plotEmbedding;
    }

    public ObjectId getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public int getYear() {
        return year;
    }

    public List<Double> getPlotEmbedding() {
        return plotEmbedding;
    }
}

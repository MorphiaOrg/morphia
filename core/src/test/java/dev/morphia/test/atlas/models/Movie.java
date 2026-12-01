package dev.morphia.test.atlas.models;

import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Property;

import org.bson.types.ObjectId;

@Entity("movies")
public class Movie {
    @Id
    private ObjectId id;
    private String title;
    @Property("plot_embedding")
    private List<Double> plotEmbedding;

    public Movie() {
    }

    public Movie(String title, List<Double> plotEmbedding) {
        this.title = title;
        this.plotEmbedding = plotEmbedding;
    }

    public ObjectId getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public List<Double> getPlotEmbedding() {
        return plotEmbedding;
    }
}

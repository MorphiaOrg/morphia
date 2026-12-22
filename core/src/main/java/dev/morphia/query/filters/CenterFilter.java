package dev.morphia.query.filters;

import com.mongodb.client.model.geojson.Point;
import com.mongodb.lang.NonNull;

import dev.morphia.Datastore;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

class CenterFilter extends Filter {
    private final double radius;

    protected CenterFilter(String filterName, String field, Point value, double radius) {
        super(filterName, field, value);
        this.radius = radius;
    }

    @Override
    public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
        boolean not = isNotInArrayFilter(writer);
        writer.writeStartDocument(path(datastore.getMapper()));
        if (not) {
            writer.writeStartDocument("$not");
        }
        writer.writeStartDocument("$geoWithin");

        writer.writeStartArray(getName());
        Point center = getValue();
        writer.writeStartArray();
        for (Double value : center.getPosition().getValues()) {
            writer.writeDouble(value);
        }
        writer.writeEndArray();
        writer.writeDouble(radius);
        writer.writeEndArray();

        writer.writeEndDocument();
        if (not) {
            writer.writeEndDocument();
        }
        writer.writeEndDocument();
    }

    @Override
    @NonNull
    public Point getValue() {
        Object value = super.getValue();
        if (value != null) {
            return (Point) value;
        }
        throw new NullPointerException();

    }
}

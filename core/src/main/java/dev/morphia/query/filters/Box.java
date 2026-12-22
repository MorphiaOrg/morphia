package dev.morphia.query.filters;

import com.mongodb.client.model.geojson.Point;

import dev.morphia.Datastore;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

class Box extends Filter {

    private final Point bottomLeft;
    private final Point upperRight;

    protected Box(String field, Point bottomLeft, Point upperRight) {
        super("$box", field, null);
        this.bottomLeft = bottomLeft;
        this.upperRight = upperRight;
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
        writer.writeStartArray();
        for (Double value : bottomLeft.getPosition().getValues()) {
            writer.writeDouble(value);
        }
        writer.writeEndArray();
        writer.writeStartArray();
        for (Double value : upperRight.getPosition().getValues()) {
            writer.writeDouble(value);
        }
        writer.writeEndArray();
        writer.writeEndArray();

        writer.writeEndDocument();
        if (not) {
            writer.writeEndDocument();
        }
        writer.writeEndDocument();
    }
}

package dev.morphia.mapping.codec.pojo;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import dev.morphia.Datastore;
import dev.morphia.Morphia;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.config.MorphiaConfig;

import org.bson.BsonBinaryReader;
import org.bson.BsonBinaryWriter;
import org.bson.BsonDocument;
import org.bson.codecs.BsonDocumentCodec;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.io.BasicOutputBuffer;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A base type's encoder hands subtypes to their own codecs, and remembers which it has handed off so later values skip
 * the registry lookup. The results must be what deciding afresh each time would give.
 */
public class TestSubtypeHandoff {
    private static final EncoderContext CONTEXT = EncoderContext.builder().build();

    @Test
    public void subtypesEncodeThroughTheirOwnCodecs() {
        withDatastore(datastore -> {
            Codec<Shape> shapes = datastore.getCodecRegistry().get(Shape.class);
            Codec<Circle> circles = datastore.getCodecRegistry().get(Circle.class);
            Codec<Square> squares = datastore.getCodecRegistry().get(Square.class);

            Circle circle = new Circle("red", 2.5);
            Square square = new Square("blue", 4);
            // repeated, so later values of each class take the remembered handoff
            for (int i = 0; i < 3; i++) {
                assertEquals(encode(circles, circle), encode(shapes, circle));
                assertEquals(encode(squares, square), encode(shapes, square));
            }
            assertTrue(encode(shapes, circle).getString("_t").getValue().endsWith("Circle"));
        });
    }

    @Test
    public void anEncoderThatDecidesPerValueIsAskedEveryTime() {
        withDatastore(datastore -> {
            MorphiaCodec<Shape> shapes = (MorphiaCodec<Shape>) datastore.getCodecRegistry().get(Shape.class);
            CountingEncoder encoder = new CountingEncoder(shapes);
            shapes.setEncoder(encoder);

            Circle circle = new Circle("red", 2.5);
            encode(shapes, circle);
            encode(shapes, circle);
            encode(shapes, circle);
            assertEquals(3, encoder.asked, "a subclass may decide differently for each value");
        });
    }

    private static void withDatastore(Consumer<Datastore> test) {
        // nothing here talks to a server
        try (MongoClient client = MongoClients.create("mongodb://localhost:1")) {
            Datastore datastore = Morphia.createDatastore(client, MorphiaConfig.load()
                    .database("subtype_handoff")
                    .applyIndexes(false)
                    .applyCaps(false)
                    .applyDocumentValidations(false));
            datastore.getMapper().map(Shape.class, Circle.class, Square.class);
            test.accept(datastore);
        }
    }

    private static <T> BsonDocument encode(Codec<T> codec, T value) {
        BasicOutputBuffer buffer = new BasicOutputBuffer();
        try (BsonBinaryWriter writer = new BsonBinaryWriter(buffer)) {
            codec.encode(writer, value, CONTEXT);
        }
        try (BsonBinaryReader reader = new BsonBinaryReader(ByteBuffer.wrap(buffer.toByteArray()))) {
            return new BsonDocumentCodec().decode(reader, DecoderContext.builder().build());
        }
    }

    private static final class CountingEncoder extends EntityEncoder<Shape> {
        private int asked;

        private CountingEncoder(MorphiaCodec<Shape> codec) {
            super(codec);
        }

        @Override
        protected <S, V> boolean areEquivalentTypes(Class<S> t1, Class<V> t2) {
            asked++;
            return super.areEquivalentTypes(t1, t2);
        }
    }

    @Entity("shapes")
    private abstract static class Shape {
        @Id
        ObjectId id = new ObjectId();
        String color;

        Shape() {
        }

        Shape(String color) {
            this.color = color;
        }
    }

    @Entity("shapes")
    private static class Circle extends Shape {
        double radius;

        Circle() {
        }

        Circle(String color, double radius) {
            super(color);
            this.radius = radius;
        }
    }

    @Entity("shapes")
    private static class Square extends Shape {
        double side;

        Square() {
        }

        Square(String color, double side) {
            super(color);
            this.side = side;
        }
    }
}

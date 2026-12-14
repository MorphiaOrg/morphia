package dev.morphia.benchmarks;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import dev.morphia.benchmarks.models.Address;
import dev.morphia.benchmarks.models.Circle;
import dev.morphia.benchmarks.models.Drawing;
import dev.morphia.benchmarks.models.LifecycleEntity;
import dev.morphia.benchmarks.models.NestedEntity;
import dev.morphia.benchmarks.models.Profile;
import dev.morphia.benchmarks.models.Rectangle;
import dev.morphia.benchmarks.models.Shape;
import dev.morphia.benchmarks.models.SimpleEntity;
import dev.morphia.benchmarks.models.Square;
import dev.morphia.benchmarks.models.Status;

import org.bson.BsonReader;
import org.bson.BsonType;
import org.bson.BsonWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.types.ObjectId;

/**
 * Hand-written codecs for the SIMPLE, NESTED, POLYMORPHIC and LIFECYCLE models: the best a per-entity generated codec
 * (game plan Phase 6 #24) could do. They write the same bytes Morphia does and read Morphia's bytes, reaching private
 * fields through static final {@link VarHandle}s as critter's generated accessors do. They skip what Morphia does
 * beyond streaming: decode-session tracking, conversions, schema-drift fallback, and validation. So the gap they show
 * is an upper bound on what generated codecs could save, not a forecast.
 */
final class HandwrittenCodecs {
    private HandwrittenCodecs() {
    }

    static Codec<?> forModel(Models model) {
        return switch (model) {
            case SIMPLE -> new SimpleCodec();
            case NESTED -> new NestedCodec();
            case POLYMORPHIC -> new DrawingCodec();
            case LIFECYCLE -> new LifecycleCodec();
            default -> throw new IllegalArgumentException("No hand-written codec for " + model);
        };
    }

    static final List<Models> MODELS = List.of(Models.SIMPLE, Models.NESTED, Models.POLYMORPHIC, Models.LIFECYCLE);

    private static VarHandle field(Class<?> type, String name, Class<?> fieldType) {
        try {
            return MethodHandles.privateLookupIn(type, MethodHandles.lookup()).findVarHandle(type, name, fieldType);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle method(Class<?> type, String name) {
        try {
            return MethodHandles.privateLookupIn(type, MethodHandles.lookup()).findVirtual(type, name,
                    MethodType.methodType(void.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String readNullableString(BsonReader reader) {
        if (reader.getCurrentBsonType() == BsonType.NULL) {
            reader.readNull();
            return null;
        }
        return reader.readString();
    }

    static final class SimpleCodec implements Codec<SimpleEntity> {
        private static final VarHandle ID = field(SimpleEntity.class, "id", ObjectId.class);
        private static final VarHandle NAME = field(SimpleEntity.class, "name", String.class);
        private static final VarHandle AGE = field(SimpleEntity.class, "age", int.class);
        private static final VarHandle COUNT = field(SimpleEntity.class, "count", long.class);
        private static final VarHandle SCORE = field(SimpleEntity.class, "score", double.class);
        private static final VarHandle ACTIVE = field(SimpleEntity.class, "active", boolean.class);
        private static final VarHandle STATUS = field(SimpleEntity.class, "status", Status.class);
        private static final VarHandle CREATED = field(SimpleEntity.class, "created", LocalDateTime.class);

        @Override
        public void encode(BsonWriter writer, SimpleEntity value, EncoderContext context) {
            writer.writeStartDocument();
            writer.writeObjectId("_id", (ObjectId) ID.get(value));
            writer.writeString("_t", "SimpleEntity");
            writer.writeString("name", (String) NAME.get(value));
            writer.writeInt32("age", (int) AGE.get(value));
            writer.writeInt64("count", (long) COUNT.get(value));
            writer.writeDouble("score", (double) SCORE.get(value));
            writer.writeBoolean("active", (boolean) ACTIVE.get(value));
            writer.writeString("status", ((Status) STATUS.get(value)).name());
            writer.writeDateTime("created", ((LocalDateTime) CREATED.get(value)).toInstant(ZoneOffset.UTC).toEpochMilli());
            writer.writeEndDocument();
        }

        @Override
        public SimpleEntity decode(BsonReader reader, DecoderContext context) {
            SimpleEntity entity = new SimpleEntity();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "_id" -> ID.set(entity, reader.readObjectId());
                    case "name" -> NAME.set(entity, reader.readString());
                    case "age" -> AGE.set(entity, reader.readInt32());
                    case "count" -> COUNT.set(entity, reader.readInt64());
                    case "score" -> SCORE.set(entity, reader.readDouble());
                    case "active" -> ACTIVE.set(entity, reader.readBoolean());
                    case "status" -> STATUS.set(entity, Status.valueOf(reader.readString()));
                    case "created" -> CREATED.set(entity,
                            LocalDateTime.ofInstant(Instant.ofEpochMilli(reader.readDateTime()), ZoneOffset.UTC));
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return entity;
        }

        @Override
        public Class<SimpleEntity> getEncoderClass() {
            return SimpleEntity.class;
        }
    }

    static final class AddressCodec {
        private static final VarHandle STREET = field(Address.class, "street", String.class);
        private static final VarHandle CITY = field(Address.class, "city", String.class);
        private static final VarHandle POST_CODE = field(Address.class, "postCode", String.class);
        private static final VarHandle COUNTRY = field(Address.class, "country", String.class);

        static void encode(BsonWriter writer, Address value) {
            writer.writeStartDocument();
            writer.writeString("_t", "Address");
            writer.writeString("street_name", (String) STREET.get(value));
            writer.writeString("city", (String) CITY.get(value));
            writer.writeString("postCode", (String) POST_CODE.get(value));
            writer.writeString("country", (String) COUNTRY.get(value));
            writer.writeEndDocument();
        }

        static Address decode(BsonReader reader) {
            Address address = new Address();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "street_name" -> STREET.set(address, readNullableString(reader));
                    case "city" -> CITY.set(address, readNullableString(reader));
                    case "postCode" -> POST_CODE.set(address, readNullableString(reader));
                    case "country" -> COUNTRY.set(address, readNullableString(reader));
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return address;
        }
    }

    static final class NestedCodec implements Codec<NestedEntity> {
        private static final VarHandle ID = field(NestedEntity.class, "id", ObjectId.class);
        private static final VarHandle NAME = field(NestedEntity.class, "name", String.class);
        private static final VarHandle HOME = field(NestedEntity.class, "home", Address.class);
        private static final VarHandle WORK = field(NestedEntity.class, "work", Address.class);
        private static final VarHandle PROFILE = field(NestedEntity.class, "profile", Profile.class);
        private static final VarHandle BIO = field(Profile.class, "bio", String.class);
        private static final VarHandle ADDRESS = field(Profile.class, "address", Address.class);
        private static final VarHandle INTERESTS = field(Profile.class, "interests", List.class);

        @Override
        @SuppressWarnings("unchecked")
        public void encode(BsonWriter writer, NestedEntity value, EncoderContext context) {
            writer.writeStartDocument();
            writer.writeObjectId("_id", (ObjectId) ID.get(value));
            writer.writeString("_t", "NestedEntity");
            writer.writeString("name", (String) NAME.get(value));
            writer.writeName("home");
            AddressCodec.encode(writer, (Address) HOME.get(value));
            writer.writeName("work");
            AddressCodec.encode(writer, (Address) WORK.get(value));
            Profile profile = (Profile) PROFILE.get(value);
            writer.writeName("profile");
            writer.writeStartDocument();
            writer.writeString("_t", "Profile");
            writer.writeString("bio", (String) BIO.get(profile));
            writer.writeName("address");
            AddressCodec.encode(writer, (Address) ADDRESS.get(profile));
            writer.writeStartArray("interests");
            for (String interest : (List<String>) INTERESTS.get(profile)) {
                writer.writeString(interest);
            }
            writer.writeEndArray();
            writer.writeEndDocument();
            writer.writeEndDocument();
        }

        @Override
        public NestedEntity decode(BsonReader reader, DecoderContext context) {
            NestedEntity entity = new NestedEntity();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "_id" -> ID.set(entity, reader.readObjectId());
                    case "name" -> NAME.set(entity, reader.readString());
                    case "home" -> HOME.set(entity, AddressCodec.decode(reader));
                    case "work" -> WORK.set(entity, AddressCodec.decode(reader));
                    case "profile" -> PROFILE.set(entity, decodeProfile(reader));
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return entity;
        }

        private static Profile decodeProfile(BsonReader reader) {
            Profile profile = new Profile();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "bio" -> BIO.set(profile, reader.readString());
                    case "address" -> ADDRESS.set(profile, AddressCodec.decode(reader));
                    case "interests" -> {
                        List<String> interests = new ArrayList<>();
                        reader.readStartArray();
                        while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                            interests.add(reader.readString());
                        }
                        reader.readEndArray();
                        INTERESTS.set(profile, interests);
                    }
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return profile;
        }

        @Override
        public Class<NestedEntity> getEncoderClass() {
            return NestedEntity.class;
        }
    }

    static final class DrawingCodec implements Codec<Drawing> {
        private static final VarHandle ID = field(Drawing.class, "id", ObjectId.class);
        private static final VarHandle TITLE = field(Drawing.class, "title", String.class);
        private static final VarHandle SHAPES = field(Drawing.class, "shapes", List.class);
        private static final VarHandle COLOR = field(Shape.class, "color", String.class);
        private static final VarHandle RADIUS = field(Circle.class, "radius", double.class);
        private static final VarHandle SIDE = field(Square.class, "side", double.class);
        private static final VarHandle WIDTH = field(Rectangle.class, "width", double.class);
        private static final VarHandle HEIGHT = field(Rectangle.class, "height", double.class);

        @Override
        @SuppressWarnings("unchecked")
        public void encode(BsonWriter writer, Drawing value, EncoderContext context) {
            writer.writeStartDocument();
            writer.writeObjectId("_id", (ObjectId) ID.get(value));
            writer.writeString("_t", "Drawing");
            writer.writeString("title", (String) TITLE.get(value));
            writer.writeStartArray("shapes");
            for (Shape shape : (List<Shape>) SHAPES.get(value)) {
                writer.writeStartDocument();
                if (shape instanceof Circle) {
                    writer.writeString("_t", "Circle");
                    writer.writeDouble("radius", (double) RADIUS.get(shape));
                } else if (shape instanceof Square) {
                    writer.writeString("_t", "Square");
                    writer.writeDouble("side", (double) SIDE.get(shape));
                } else {
                    writer.writeString("_t", "Rectangle");
                    writer.writeDouble("width", (double) WIDTH.get(shape));
                    writer.writeDouble("height", (double) HEIGHT.get(shape));
                }
                writer.writeString("color", (String) COLOR.get(shape));
                writer.writeEndDocument();
            }
            writer.writeEndArray();
            writer.writeEndDocument();
        }

        @Override
        public Drawing decode(BsonReader reader, DecoderContext context) {
            Drawing drawing = new Drawing();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "_id" -> ID.set(drawing, reader.readObjectId());
                    case "title" -> TITLE.set(drawing, reader.readString());
                    case "shapes" -> {
                        List<Shape> shapes = new ArrayList<>();
                        reader.readStartArray();
                        while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                            shapes.add(decodeShape(reader));
                        }
                        reader.readEndArray();
                        SHAPES.set(drawing, shapes);
                    }
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return drawing;
        }

        // shortcut: needs _t as the first field, which Morphia always writes; a generated codec would need the
        // late-discriminator fallback too
        private static Shape decodeShape(BsonReader reader) {
            reader.readStartDocument();
            if (!reader.readName().equals("_t")) {
                throw new IllegalStateException("expected _t first");
            }
            Shape shape = switch (reader.readString()) {
                case "Circle" -> new Circle();
                case "Square" -> new Square();
                case "Rectangle" -> new Rectangle();
                default -> throw new IllegalStateException("unknown shape");
            };
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "color" -> COLOR.set(shape, reader.readString());
                    case "radius" -> RADIUS.set((Circle) shape, reader.readDouble());
                    case "side" -> SIDE.set((Square) shape, reader.readDouble());
                    case "width" -> WIDTH.set((Rectangle) shape, reader.readDouble());
                    case "height" -> HEIGHT.set((Rectangle) shape, reader.readDouble());
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            return shape;
        }

        @Override
        public Class<Drawing> getEncoderClass() {
            return Drawing.class;
        }
    }

    static final class LifecycleCodec implements Codec<LifecycleEntity> {
        private static final VarHandle ID = field(LifecycleEntity.class, "id", ObjectId.class);
        private static final VarHandle NAME = field(LifecycleEntity.class, "name", String.class);
        private static final VarHandle VERSION = field(LifecycleEntity.class, "version", long.class);
        private static final MethodHandle PRE_PERSIST = method(LifecycleEntity.class, "prePersist");
        private static final MethodHandle POST_LOAD = method(LifecycleEntity.class, "postLoad");

        @Override
        public void encode(BsonWriter writer, LifecycleEntity value, EncoderContext context) {
            try {
                PRE_PERSIST.invokeExact(value);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
            writer.writeStartDocument();
            writer.writeObjectId("_id", (ObjectId) ID.get(value));
            writer.writeString("_t", "LifecycleEntity");
            writer.writeString("name", (String) NAME.get(value));
            writer.writeInt64("version", (long) VERSION.get(value));
            writer.writeEndDocument();
        }

        @Override
        public LifecycleEntity decode(BsonReader reader, DecoderContext context) {
            LifecycleEntity entity = new LifecycleEntity();
            reader.readStartDocument();
            while (reader.readBsonType() != BsonType.END_OF_DOCUMENT) {
                switch (reader.readName()) {
                    case "_id" -> ID.set(entity, reader.readObjectId());
                    case "name" -> NAME.set(entity, reader.readString());
                    case "version" -> VERSION.set(entity, reader.readInt64());
                    default -> reader.skipValue();
                }
            }
            reader.readEndDocument();
            try {
                POST_LOAD.invokeExact(entity);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
            return entity;
        }

        @Override
        public Class<LifecycleEntity> getEncoderClass() {
            return LifecycleEntity.class;
        }
    }
}

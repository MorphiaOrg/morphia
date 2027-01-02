package com.example;

import com.mongodb.client.MongoClients;

import dev.morphia.MorphiaDatastore;
import dev.morphia.config.ManualMorphiaConfig;
import dev.morphia.critter.CritterClassLoader;
import dev.morphia.mapping.CritterMapper;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MapperType;
import dev.morphia.mapping.ReflectiveMapper;
import dev.morphia.mapping.codec.pojo.MorphiaCodec;
import dev.morphia.mapping.codec.pojo.critter.CritterEntityModel;

import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;

public class AotCacheApp {
    public static void main(String[] args) {
        System.out.println("app started");
        String expected = args[0];
        boolean reflection = expected.equals("reflection");
        var config = ManualMorphiaConfig.configure().database("aot-cache")
                .mapper(reflection ? MapperType.REFLECTION : MapperType.CRITTER)
                .applyIndexes(false).applyCaps(false).applyDocumentValidations(false);

        Mapper mapper = reflection ? new ReflectiveMapper(config) : new CritterMapper(config);
        mapper.map(Book.class);

        try (var client = MongoClients.create("mongodb://127.0.0.1:1/?directConnection=true")) {
            var registry = new MorphiaDatastore(client, config, mapper).getCodecRegistry();
            var codec = (MorphiaCodec<Book>) registry.get(Book.class);
            var model = codec.getEntityModel();
            var loader = model.getClass().getClassLoader();
            String actual = "reflection";
            if (model instanceof CritterEntityModel) {
                actual = loader instanceof CritterClassLoader ? "runtime" : "generated";
            }
            System.out.println("tier=" + actual);
            System.out.println("codec model=" + model.getClass().getName());
            System.out.println("codec model matches mapper=" + (model == mapper.getEntityModel(Book.class)));

            Book book = new Book();
            book.id = "book-1";
            book.title = "Dune";
            book.year = 1965;
            var document = new BsonDocument();
            codec.encode(new BsonDocumentWriter(document), book, EncoderContext.builder().build());
            Book decoded = codec.decode(new BsonDocumentReader(document), DecoderContext.builder().build());
            System.out.println("round trip=" + decoded.id + "," + decoded.title + "," + decoded.year);
        }
    }
}

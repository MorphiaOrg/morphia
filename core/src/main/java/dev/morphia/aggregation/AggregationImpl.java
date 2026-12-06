package dev.morphia.aggregation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.WriteConcern;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.Collation;
import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.aggregation.stages.AddFields;
import dev.morphia.aggregation.stages.Densify;
import dev.morphia.aggregation.stages.Fill;
import dev.morphia.aggregation.stages.GeoNear;
import dev.morphia.aggregation.stages.GraphLookup;
import dev.morphia.aggregation.stages.Limit;
import dev.morphia.aggregation.stages.Lookup;
import dev.morphia.aggregation.stages.Match;
import dev.morphia.aggregation.stages.Merge;
import dev.morphia.aggregation.stages.Out;
import dev.morphia.aggregation.stages.RankFusion;
import dev.morphia.aggregation.stages.Redact;
import dev.morphia.aggregation.stages.Sample;
import dev.morphia.aggregation.stages.Score;
import dev.morphia.aggregation.stages.ScoreFusion;
import dev.morphia.aggregation.stages.Set;
import dev.morphia.aggregation.stages.SetWindowFields;
import dev.morphia.aggregation.stages.Skip;
import dev.morphia.aggregation.stages.Sort;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.aggregation.stages.Unset;
import dev.morphia.aggregation.stages.Unwind;
import dev.morphia.aggregation.stages.VectorSearch;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.codec.DecodeSession;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.MorphiaCursor;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.internal.DeferredDecoding;
import dev.morphia.sofia.Sofia;

import org.bson.Document;
import org.bson.RawBsonDocument;
import org.bson.codecs.configuration.CodecRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * @param <T> the source type of the aggregation
 * @hidden
 * @morphia.internal
 * @since 2.0
 */
@MorphiaInternal
public class AggregationImpl<T> implements Aggregation<T> {
    private static final Logger LOG = LoggerFactory.getLogger(AggregationImpl.class);

    /**
     * The stages after which documents still have the entity's shape: they filter or order documents, or add fields, but keep the stored
     * fields under their stored names. After any other stage, such as {@code $group}, {@code $project} or {@code $unionWith} (whose
     * documents can have any shape), a name in a filter can be one the pipeline made up, so it is sent as given. {@code $lookup} and
     * {@code $graphLookup} keep the shape unless they write their results over one of the entity's properties.
     */
    private static final java.util.Set<Class<? extends Stage>> KEEPS_SHAPE = java.util.Set.of(AddFields.class, Densify.class,
            Fill.class, GeoNear.class, Limit.class, Match.class, RankFusion.class, Redact.class, Sample.class, Score.class,
            ScoreFusion.class, Set.class, SetWindowFields.class, Skip.class, Sort.class, Unset.class, Unwind.class, VectorSearch.class);

    private final MorphiaDatastore datastore;

    private Class<?> targetType;

    @Nullable
    private final Class<T> source;

    private final AggregationOptions options;
    // resolved when the aggregation runs, so collection(String) can still change it
    @Nullable
    private MongoCollection<T> collection;

    // set, instead of collection, for a database-level aggregation
    @Nullable
    private MongoDatabase database;

    private final List<Stage> stages = new ArrayList<>();

    private MorphiaCursor<T> iterator;

    private String terminated;

    private boolean entityShaped = true;

    public AggregationImpl() {
        collection = null;
        database = null;
        source = null;
        options = null;
        datastore = null;
    }

    /**
     * @param datastore  the datastore to use
     * @param source     the source type, or null for collection-based aggregation
     * @param targetType the result type
     * @param options    the aggregation options
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @SuppressWarnings("unchecked")
    public AggregationImpl(MorphiaDatastore datastore, @Nullable Class<T> source, Class<T> targetType, AggregationOptions options) {
        this.datastore = datastore;
        this.source = source;
        this.options = options;
        this.targetType = targetType;
        this.database = null;
    }

    /**
     * Creates a database-level aggregation: one with no source collection.
     *
     * @param datastore  the datastore to use
     * @param database   the database to aggregate on
     * @param targetType the result type
     * @param options    the aggregation options
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public AggregationImpl(MorphiaDatastore datastore, MongoDatabase database, Class<T> targetType, AggregationOptions options) {
        this.datastore = datastore;
        this.database = database;
        this.source = null;
        this.collection = null;
        this.options = options;
        this.targetType = targetType;
        // no collection means no entity whose names the filters could map
        this.entityShaped = false;
    }

    @Override
    public Aggregation<T> pipeline(Stage... stages) {
        for (Stage stage : stages) {
            if (terminated != null) {
                throw new IllegalArgumentException(Sofia.aggregationTerminated(terminated));
            }
            addStage(stage);
            if (stage instanceof Merge || stage instanceof Out) {
                terminated = stage.stageName();
                iterator = iterator();
            } else if (entityShaped) {
                mapFilters(stage);
            }
            entityShaped = entityShaped && keepsShape(stage);
        }
        return this;
    }

    /**
     * Maps the field names in a stage's filters to their stored names. A fusion stage's input pipelines run against the collection's
     * documents, so their stages are mapped too, up to a stage that changes the documents' shape. Names that aren't entity fields are
     * sent as given.
     */
    private void mapFilters(Stage stage) {
        Filter[] filters = null;
        if (stage instanceof Match match) {
            filters = match.getFilters();
        } else if (stage instanceof GeoNear geoNear) {
            filters = geoNear.getFilters();
        } else if (stage instanceof VectorSearch vectorSearch) {
            filters = Stream.of(vectorSearch.filters(), vectorSearch.parentFilters())
                    .filter(Objects::nonNull)
                    .flatMap(Arrays::stream)
                    .toArray(Filter[]::new);
        } else if (stage instanceof RankFusion rankFusion) {
            rankFusion.pipelines().values().forEach(this::mapInputPipeline);
        } else if (stage instanceof ScoreFusion scoreFusion) {
            scoreFusion.pipelines().values().forEach(this::mapInputPipeline);
        }
        if (filters != null) {
            Arrays.stream(filters).forEach(f -> f.entityType(source));
        }
    }

    private void mapInputPipeline(List<Stage> pipeline) {
        for (Stage stage : pipeline) {
            mapFilters(stage);
            if (!keepsShape(stage)) {
                return;
            }
        }
    }

    private boolean keepsShape(Stage stage) {
        if (stage instanceof Lookup lookup) {
            return !isProperty(lookup.getAs());
        } else if (stage instanceof GraphLookup graphLookup) {
            return !isProperty(graphLookup.getAs());
        }
        return KEEPS_SHAPE.contains(stage.getClass());
    }

    /**
     * @return true if the top-level field of the path is a property of the entity or one of its mapped subtypes: after a stage writes over
     *         it, it no longer holds
     *         what the entity says it does, so a filter on it, such as one through a {@code @Reference} property a {@code $lookup}
     *         replaced with the referenced documents, can't be mapped
     */
    private boolean isProperty(@Nullable String path) {
        EntityModel model = datastore.getMapper().mapEntity(source);
        if (path == null || model == null) {
            return false;
        }
        // filters resolve names against the mapped subtypes too
        String field = path.split("\\.", 2)[0];
        return model.getProperty(field) != null || model.allSubtypes().stream().anyMatch(subtype -> subtype.getProperty(field) != null);
    }

    @Override
    public void close() throws Exception {
        if (iterator != null) {
            iterator.close();
            iterator = null;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public MorphiaCursor<T> iterator() {
        if (iterator == null) {
            List<Document> pipeline = pipeline();
            if (LOG.isDebugEnabled()) {
                LOG.debug("pipeline = " + pipeline);
            }
            // a pipeline can reshape documents freely, so nothing it returns is cached as the stored entity
            DecodeSession session = DecodeSession.forPartialResults(datastore.getMapper().getConfig());
            if (DeferredDecoding.required(datastore)) {
                iterator = new MorphiaCursor<>(session, () -> {
                    MongoCursor<RawBsonDocument> raw = (MongoCursor<RawBsonDocument>) (MongoCursor<?>) run(pipeline,
                            RawBsonDocument.class).iterator();
                    CodecRegistry registry = database != null ? database.getCodecRegistry() : collection().getCodecRegistry();
                    return (MongoCursor<T>) DeferredDecoding.cursor(raw, registry, targetType);
                });
            } else {
                iterator = new MorphiaCursor<>(session, () -> (MongoCursor<T>) run(pipeline, targetType).iterator());
            }
        }
        MorphiaCursor<T> cursor = iterator;
        iterator = null;
        return cursor;
    }

    private AggregateIterable<?> run(List<Document> pipeline, Class<?> resultType) {
        return database != null
                ? options.apply(pipeline, datastore, database, resultType)
                : options.apply(pipeline, datastore, collection(), resultType);
    }

    @SuppressWarnings("unchecked")
    private MongoCollection<T> collection() {
        if (collection == null) {
            if (options.collection() != null) {
                collection = (MongoCollection<T>) datastore.getDatabase().getCollection(options.collection());
            } else if (source != null && datastore.getMapper().mapEntity(source) != null) {
                collection = datastore.getCollection(source);
            } else {
                throw new IllegalStateException(Sofia.aggregationCollectionName());
            }
        }
        return collection;
    }

    private Aggregation<T> configure(Consumer<AggregationOptions> setter) {
        if (terminated != null) {
            throw new IllegalStateException(Sofia.aggregationExecuted(terminated));
        }
        setter.accept(options);
        return this;
    }

    @Override
    public Aggregation<T> allowDiskUse(boolean allowDiskUse) {
        return configure(o -> o.allowDiskUse(allowDiskUse));
    }

    @Override
    public Aggregation<T> batchSize(int batchSize) {
        return configure(o -> o.batchSize(batchSize));
    }

    @Override
    public Aggregation<T> bypassDocumentValidation(boolean bypassDocumentValidation) {
        return configure(o -> o.bypassDocumentValidation(bypassDocumentValidation));
    }

    @Override
    public Aggregation<T> collation(Collation collation) {
        return configure(o -> o.collation(collation));
    }

    @Override
    public Aggregation<T> collection(String collection) {
        if (database != null) {
            throw new IllegalArgumentException(Sofia.aggregationDatabaseCollection(collection));
        }
        return configure(o -> {
            o.collection(collection);
            this.collection = null;
        });
    }

    @Override
    public Aggregation<T> comment(String comment) {
        return configure(o -> o.comment(comment));
    }

    @Override
    public Aggregation<T> database(String database) {
        if (this.database == null) {
            throw new IllegalArgumentException(Sofia.aggregationCollectionDatabase(database));
        }
        return configure(o -> {
            o.database(database);
            this.database = datastore.getDatabase(database);
        });
    }

    @Override
    public Aggregation<T> hint(String hint) {
        return configure(o -> o.hint(hint));
    }

    @Override
    public Aggregation<T> hint(Document hint) {
        return configure(o -> o.hint(hint));
    }

    @Override
    public Aggregation<T> let(Document variables) {
        return configure(o -> o.let(variables));
    }

    @Override
    public Aggregation<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit) {
        return configure(o -> o.maxAwaitTime(maxAwaitTime, timeUnit));
    }

    @Override
    public Aggregation<T> maxTime(long maxTime, TimeUnit timeUnit) {
        return configure(o -> o.maxTime(maxTime, timeUnit));
    }

    @Override
    public Aggregation<T> readConcern(ReadConcern readConcern) {
        return configure(o -> o.readConcern(readConcern));
    }

    @Override
    public Aggregation<T> readPreference(ReadPreference readPreference) {
        return configure(o -> o.readPreference(readPreference));
    }

    @Override
    public Aggregation<T> timeoutMode(TimeoutMode timeoutMode) {
        return configure(o -> o.timeoutMode(timeoutMode));
    }

    @Override
    public Aggregation<T> writeConcern(WriteConcern writeConcern) {
        return configure(o -> o.writeConcern(writeConcern));
    }

    /**
     * @return the encoded pipeline
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public List<Document> pipeline() {
        return stages.stream()
                .map(stage -> DocumentWriter.encode(stage, datastore.getMapper(), datastore.getCodecRegistry()))
                .collect(Collectors.toList());
    }

    private Aggregation<T> addStage(Stage stage) {
        stages.add(stage);
        return this;
    }
}

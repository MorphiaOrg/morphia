package dev.morphia;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.mongodb.ClientSessionOptions;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.MongoCommandException;
import com.mongodb.MongoDriverInformation;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.WriteConcern;
import com.mongodb.bulk.BulkWriteError;
import com.mongodb.client.AggregateIterable;
import com.mongodb.client.ChangeStreamIterable;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.ValidationOptions;
import com.mongodb.client.model.geojson.codecs.GeoJsonCodecProvider;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.InsertManyResult;
import com.mongodb.client.result.InsertOneResult;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;

import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.AggregationOptions;
import dev.morphia.aggregation.codecs.AggregationCodecProvider;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.CappedAt;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Reference;
import dev.morphia.annotations.ShardKeys;
import dev.morphia.annotations.ShardOptions;
import dev.morphia.annotations.Validation;
import dev.morphia.annotations.internal.IndexHelper;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.internal.BulkWriteFailures;
import dev.morphia.internal.CollectionConfigurable;
import dev.morphia.internal.CollectionConfiguration;
import dev.morphia.internal.DispatchingCodec;
import dev.morphia.internal.MorphiaInternals;
import dev.morphia.internal.ReadConfigurable;
import dev.morphia.internal.WriteConfigurable;
import dev.morphia.mapping.CritterMapper;
import dev.morphia.mapping.EntityModelImporter;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.ReflectiveMapper;
import dev.morphia.mapping.ShardKeyType;
import dev.morphia.mapping.codec.EnumCodecProvider;
import dev.morphia.mapping.codec.MemoizingCodecRegistry;
import dev.morphia.mapping.codec.MorphiaCodecProvider;
import dev.morphia.mapping.codec.MorphiaExpressionCodecProvider;
import dev.morphia.mapping.codec.MorphiaFilterCodecProvider;
import dev.morphia.mapping.codec.MorphiaTypesCodecProvider;
import dev.morphia.mapping.codec.MorphiaUpdateOperatorCodecProvider;
import dev.morphia.mapping.codec.PrimitiveCodecRegistry;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.MergingEncoder;
import dev.morphia.mapping.codec.pojo.MorphiaCodec;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.codec.reader.DocumentReader;
import dev.morphia.mapping.codec.references.ReferenceCodec;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.CountOptions;
import dev.morphia.query.FindAndDeleteOptions;
import dev.morphia.query.FindOptions;
import dev.morphia.query.Query;
import dev.morphia.query.QueryFactory;
import dev.morphia.query.UpdateException;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.sofia.Sofia;
import dev.morphia.transactions.MorphiaSession;
import dev.morphia.transactions.MorphiaTransaction;
import dev.morphia.transactions.SessionDatastore;

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.updates.UpdateOperators.set;
import static dev.morphia.sofia.Sofia.noDocumentsUpdated;
import static dev.morphia.sofia.Sofia.noShardKeyMatch;
import static java.lang.String.format;
import static java.util.Arrays.stream;
import static java.util.stream.Collectors.joining;
import static org.bson.Document.parse;
import static org.bson.codecs.configuration.CodecRegistries.fromCodecs;
import static org.bson.codecs.configuration.CodecRegistries.fromProviders;
import static org.bson.codecs.configuration.CodecRegistries.fromRegistries;

/**
 * A generic (type-safe) wrapper around mongodb collections
 *
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
@SuppressWarnings({ "unchecked", "rawtypes" })
public class MorphiaDatastore implements Datastore {
    private static final Logger LOG = LoggerFactory.getLogger(Datastore.class);

    private static final MongoDriverInformation DRIVER_INFO = buildDriverInfo();

    private static MongoDriverInformation buildDriverInfo() {
        MongoDriverInformation.Builder builder = MongoDriverInformation.builder().driverName("Morphia");
        String version = MorphiaDatastore.class.getPackage().getImplementationVersion();
        if (version != null) {
            builder.driverVersion(version);
        }
        return builder.build();
    }

    private static void appendMongoClientMetadata(MongoClient mongoClient) {
        try {
            mongoClient.appendMetadata(DRIVER_INFO);
        } catch (Throwable e) {
            // appendMetadata is only available in driver 5.6+
        }
    }

    private final CodecRegistry codecRegistry;

    private final Mapper mapper;

    private final MongoClient mongoClient;

    private final QueryFactory queryFactory;

    private final List<MorphiaCodecProvider> morphiaCodecProviders = new ArrayList<>();
    // loaded once, by the datastore that first registered their models; copies share them for their codec providers
    private final List<EntityModelImporter> importers;
    private final ClassLoader classLoader;
    private MongoDatabase database;
    // each entity type's collection, with the entity's write concern applied
    private final Map<Class<?>, MongoCollection<?>> collections = new ConcurrentHashMap<>();
    private DatastoreOperations operations;
    // the database with a codec that dispatches on each document's class, for list inserts mixing entity classes
    @Nullable
    private volatile MongoDatabase batchDatabase;

    /**
     * @param client the mongo client
     * @param config the config
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public MorphiaDatastore(MongoClient client, MorphiaConfig config) {
        this(client, config, MorphiaInternals.contextClassLoader());
    }

    /**
     * @param client      the mongo client
     * @param config      the config
     * @param classLoader the classloader to use for class and resource resolution
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public MorphiaDatastore(MongoClient client, MorphiaConfig config, ClassLoader classLoader) {
        this(client, config, createMapper(config, classLoader), classLoader, true);
    }

    /**
     * Builds a datastore around an already-mapped {@link Mapper} (e.g. one cloned from a
     * previously-built mapper via its config-overriding copy constructor), skipping the
     * classpath scan/mapping of {@code config.packages()} since the mapper's entity graph
     * is assumed to already be populated.
     *
     * @param client the mongo client
     * @param config the config
     * @param mapper an already-populated mapper
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public MorphiaDatastore(MongoClient client, MorphiaConfig config, Mapper mapper) {
        this(client, config, mapper, MorphiaInternals.contextClassLoader(), false);
    }

    private MorphiaDatastore(MongoClient client, MorphiaConfig config, Mapper mapper, ClassLoader classLoader,
            boolean mapPackages) {
        this.classLoader = classLoader != null ? classLoader : MorphiaDatastore.class.getClassLoader();
        this.mongoClient = client;
        appendMongoClientMetadata(client);
        this.mapper = mapper;
        this.queryFactory = mapper.getConfig().queryFactory();
        this.importers = importModels();

        MongoDatabase clientDatabase = mongoClient.getDatabase(config.database());
        codecRegistry = buildRegistry(clientDatabase.getCodecRegistry());

        this.database = clientDatabase.withCodecRegistry(this.codecRegistry);
        operations = new CollectionOperations();

        if (mapPackages) {
            config.packages().forEach(packageName -> {
                Sofia.logMappingPackage(packageName);
                mapper.mapPackage(packageName);
            });
        }
        if (config.applyCaps()) {
            applyCaps();
        }
        if (config.applyIndexes()) {
            applyIndexes();
        }
        if (config.applyDocumentValidations()) {
            applyDocumentValidations();
        }
    }

    private List<EntityModelImporter> importModels() {
        List<EntityModelImporter> importers = new ArrayList<>();
        for (EntityModelImporter importer : ServiceLoader.load(EntityModelImporter.class)) {
            for (EntityModel model : importer.getModels(getMapper())) {
                mapper.register(model);
            }

            morphiaCodecProviders.add(importer.getCodecProvider(this));
            importers.add(importer);
        }
        return List.copyOf(importers);
    }

    private CodecRegistry buildRegistry(CodecRegistry codecRegistry) {
        morphiaCodecProviders.add(new MorphiaCodecProvider(this));

        List<CodecProvider> providers = new ArrayList<>();
        mapper.getConfig().codecProviders().ifPresent(providers::addAll);

        providers.addAll(List.of(new MorphiaTypesCodecProvider(this),
                new PrimitiveCodecRegistry(codecRegistry),
                new EnumCodecProvider(),
                new MorphiaExpressionCodecProvider(this),
                new MorphiaFilterCodecProvider(this),
                new MorphiaUpdateOperatorCodecProvider(this),
                new AggregationCodecProvider(this)));

        providers.addAll(morphiaCodecProviders);
        providers.add(codecRegistry);
        providers.add(new GeoJsonCodecProvider());
        return new MemoizingCodecRegistry(fromProviders(providers));
    }

    private void applyCaps() {
        List<String> collectionNames = database.listCollectionNames().into(new ArrayList<>());
        for (EntityModel model : mapper.getMappedEntities()) {
            Entity entityAnnotation = model.getEntityAnnotation();
            if (entityAnnotation != null) {
                CappedAt cappedAt = entityAnnotation.cap();
                if (cappedAt.value() > 0 || cappedAt.count() > 0) {
                    final CappedAt cap = entityAnnotation.cap();
                    final String collName = model.collectionName();
                    final CreateCollectionOptions dbCapOpts = new CreateCollectionOptions()
                            .capped(true);
                    if (cap.value() > 0) {
                        dbCapOpts.sizeInBytes(cap.value());
                    }
                    if (cap.count() > 0) {
                        dbCapOpts.maxDocuments(cap.count());
                    }
                    final MongoDatabase database = getDatabase();
                    if (collectionNames.contains(collName)) {
                        final Document dbResult = database.runCommand(new Document("collstats", collName));
                        if (dbResult.getBoolean("capped", false)) {
                            LOG.debug("MongoCollection already exists and is capped already; doing nothing. " + dbResult);
                        } else {
                            LOG.warn("MongoCollection already exists with same name(" + collName
                                    + ") and is not capped; not creating capped version!");
                        }
                    } else {
                        getDatabase().createCollection(collName, dbCapOpts);
                        LOG.debug("Created capped MongoCollection ({}) with opts {}", collName, dbCapOpts);
                    }
                }
            }
        }
    }

    public void applyIndexes() {
        if (mapper.getMappedEntities().isEmpty()) {
            LOG.warn(Sofia.noMappedClasses());
        }
        final IndexHelper indexHelper = new IndexHelper(mapper);
        for (EntityModel model : mapper.getMappedEntities()) {
            if (model.getIdProperty() != null) {
                indexHelper.createIndex(getCollection(model.getType()), model);
            }
        }
    }

    public void applyDocumentValidations() {
        for (EntityModel model : mapper.getMappedEntities()) {
            enableDocumentValidation(model);
        }
    }

    /**
     * @return the classloader used by this Datastore
     */
    public ClassLoader getClassLoader() {
        return classLoader;
    }

    private static Mapper createMapper(MorphiaConfig config, ClassLoader classLoader) {
        return switch (config.mapper()) {
            case CRITTER -> new CritterMapper(config, classLoader);
            case REFLECTION -> new ReflectiveMapper(config, classLoader);
        };
    }

    /**
     * @return this datastore's entity codec providers, in lookup order
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public List<MorphiaCodecProvider> getMorphiaCodecProviders() {
        return Collections.unmodifiableList(morphiaCodecProviders);
    }

    /**
     * @return the Mapper used by this Datastore
     */
    public Mapper getMapper() {
        return mapper;
    }

    /**
     * @param property a mapped property
     * @return the codec this datastore uses for the property, or null if it has none
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public Codec<?> getPropertyCodec(PropertyModel property) {
        Codec<?> codec = codecRegistry.get(property.getEntityModel().getType());
        if (codec instanceof MorphiaCodec<?> morphiaCodec) {
            return morphiaCodec.getPlan().codec(property);
        }
        // the entity's codec was replaced, so there's no plan to ask; references still need one bound to this datastore
        return property.hasAnnotation(Reference.class) ? new ReferenceCodec(this, property) : null;
    }

    /**
     * Enables any document validation defined on the class
     *
     * @param model the model to use
     */
    private void enableDocumentValidation(EntityModel model) {
        Validation validation = model.getAnnotation(Validation.class);
        String collectionName = model.collectionName();
        if (validation != null) {
            try {
                getDatabase().runCommand(new Document("collMod", collectionName)
                        .append("validator", parse(validation.value()))
                        .append("validationLevel", validation.level().getValue())
                        .append("validationAction", validation.action().getValue()));
            } catch (MongoCommandException e) {
                if (e.getCode() == 26) {
                    database.createCollection(collectionName,
                            new CreateCollectionOptions()
                                    .validationOptions(new ValidationOptions()
                                            .validator(parse(validation.value()))
                                            .validationLevel(validation.level())
                                            .validationAction(validation.action())));
                } else {
                    throw e;
                }
            }
        }
    }

    /**
     * Copy constructor for a datastore
     *
     * @param datastore the datastore to clone
     * @hidden
     * @morphia.internal
     * @since 2.0
     */
    public MorphiaDatastore(MorphiaDatastore datastore) {
        this.mongoClient = datastore.mongoClient;
        this.classLoader = datastore.classLoader;
        this.database = mongoClient.getDatabase(datastore.mapper.getConfig().database());
        // the mapper holds no datastore-bound state, so a copy (a session, say) shares it rather than mapping
        // everything again. its codecs are its own: they're built against this datastore's registry
        this.mapper = datastore.mapper;
        this.queryFactory = datastore.queryFactory;
        this.operations = datastore.operations;
        this.importers = datastore.importers;
        // the importers' models are already registered with the shared mapper; only their codecs are per datastore
        importers.forEach(importer -> morphiaCodecProviders.add(importer.getCodecProvider(this)));
        codecRegistry = buildRegistry(mongoClient.getDatabase(mapper.getConfig().database()).getCodecRegistry());
        this.database = database.withCodecRegistry(codecRegistry);
    }

    @Override
    public <S, T> Aggregation<T> aggregate(@Nullable Class<S> source, Class<T> target, AggregationOptions options) {
        return new AggregationImpl(this, source, target, options);
    }

    @Override
    public <T> ChangeStreamIterable<T> watch(Class<T> type, Stage... pipeline) {
        List<Document> stages = Arrays.stream(pipeline)
                .map(stage -> DocumentWriter.encode(stage, mapper, codecRegistry))
                .toList();
        return operations.watch(getCollection(type), stages);
    }

    @Override
    public <T> Aggregation<T> aggregateDatabase(Class<T> target, AggregationOptions options) {
        MongoDatabase db = options.database() != null
                ? getMongoClient().getDatabase(options.database()).withCodecRegistry(codecRegistry)
                : getDatabase();
        return new AggregationImpl<>(this, db, target, options);
    }

    @Override
    public <T> DeleteResult delete(T entity) {
        return delete(entity, new DeleteOptions());
    }

    @Override
    public <T> DeleteResult delete(T entity, DeleteOptions options) {
        if (entity instanceof Class<?> type) {
            throw new MappingException(Sofia.deleteWithClass(type.getSimpleName()));
        }
        Object id = mapper.getId(entity);
        return id != null
                ? find(entity.getClass())
                        .filter(eq("_id", id))
                        .delete(options)
                : new NoDeleteResult();
    }

    @Override
    public <T> Query<T> find(Class<T> type, FindOptions options) {
        return queryFactory.createQuery(this, type, options);
    }

    @Override
    public <T> Query<T> find(Class<T> type, Document nativeQuery) {
        return find(type, nativeQuery, new FindOptions());
    }

    @Override
    public <T> Query<T> find(Class<T> type, Document nativeQuery, FindOptions options) {
        return queryFactory.createQuery(this, type, options, nativeQuery);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> MongoCollection<T> getCollection(Class<T> type) {
        MongoCollection<?> collection = collections.get(type);
        if (collection == null) {
            EntityModel model = mapper.getEntityModel(type);
            MongoCollection<T> created = getDatabase().getCollection(model.collectionName(), type);
            WriteConcern concern = model.writeConcern();
            if (concern != null) {
                created = created.withWriteConcern(concern);
            }
            collection = collections.putIfAbsent(type, created);
            if (collection == null) {
                collection = created;
            }
        }
        return (MongoCollection<T>) collection;
    }

    @Override
    public MongoDatabase getDatabase() {
        return database;
    }

    @Override
    public <T> void insert(T entity, InsertOneOptions options) {
        MongoCollection<T> collection = (MongoCollection<T>) configureCollection(options, getCollection(entity.getClass()));
        VersionBumpInfo info = updateVersioning(mapper.getEntityModel(entity.getClass()), entity);

        try {
            operations.insertOne(collection, entity, options);
        } catch (MongoWriteException e) {
            info.rollbackVersion();
            throw e;
        }
    }

    @Override
    public <T> void insert(List<T> entities, InsertManyOptions options) {
        if (entities.isEmpty()) {
            return;
        }

        warnOnAlternateCollection(entities, options);

        BitSet hadNullId = nullIds(entities);
        BulkWriteFailures failures = new BulkWriteFailures(entities.size());
        VersionBumpInfo[] infos = new VersionBumpInfo[entities.size()];
        try {
            insertBatches(groupByCollection(indexed(entities), options), options, failures, infos);
        } catch (RuntimeException e) {
            abandonBulkWrite(entities, hadNullId, infos, failures, e);
            throw e;
        }
        finishBulkWrite(entities, hadNullId, infos, failures);
    }

    /**
     * Sends one {@code insertMany} per batch, recording the outcome. When the write stops at the first failure, everything
     * after the failed document is recorded as unprocessed.
     *
     * @param infos where to record version bumps, by position in the caller's list; null to skip versioning
     * @return true if a failure stopped the write before every batch was sent
     */
    private <T> boolean insertBatches(Map<BatchKey, List<Indexed<T>>> batches, InsertManyOptions options,
            BulkWriteFailures failures, @Nullable VersionBumpInfo[] infos) {
        boolean stopAtFailure = stopsAtFirstFailure(options);
        // an instance listed more than once is bumped once, and every occurrence shares that bump
        Map<Object, VersionBumpInfo> bumped = new IdentityHashMap<>();
        List<Entry<BatchKey, List<Indexed<T>>>> entries = new ArrayList<>(batches.entrySet());
        for (int b = 0; b < entries.size(); b++) {
            List<Indexed<T>> batch = entries.get(b).getValue();
            List<Object> list = new ArrayList<>(batch.size());
            int[] indexes = new int[batch.size()];
            for (int i = 0; i < batch.size(); i++) {
                Indexed<T> item = batch.get(i);
                list.add(item.entity());
                indexes[i] = item.index();
                if (infos != null) {
                    infos[item.index()] = bumped.computeIfAbsent(item.entity(),
                            entity -> updateVersioning(mapper.getEntityModel(entity.getClass()), entity));
                } else {
                    recordWrite(mapper.getEntityModel(item.entity().getClass()), item.entity());
                }
            }

            try {
                InsertManyResult result = operations.insertMany(batchCollection(entries.get(b).getKey()), list, options);
                if (result.wasAcknowledged()) {
                    failures.recordInserted(result.getInsertedIds().size());
                } else {
                    failures.recordUnacknowledged();
                }
            } catch (MongoBulkWriteException e) {
                if (e.getWriteErrors().isEmpty()) {
                    // only a write concern error: no document was rejected, but we can't say what's durable
                    abandonBatch(entries, b, infos, failures);
                    throw e;
                }
                failures.recordBulkFailure(e, list, indexes);
                if (stopAtFailure) {
                    int failed = e.getWriteErrors().stream().mapToInt(BulkWriteError::getIndex).max().orElseThrow();
                    batch.subList(failed + 1, batch.size()).forEach(item -> failures.recordUnprocessed(item.entity(), item.index()));
                    entries.subList(b + 1, entries.size()).forEach(entry -> entry.getValue()
                            .forEach(item -> failures.recordUnprocessed(item.entity(), item.index())));
                    return true;
                }
            } catch (RuntimeException e) {
                abandonBatch(entries, b, infos, failures);
                throw e;
            }
        }
        return false;
    }

    /**
     * The outcome of batch {@code b} is unknown, so its version bumps are rolled back, but the batches after it were never sent.
     */
    private static <T> void abandonBatch(List<Entry<BatchKey, List<Indexed<T>>>> entries, int b,
            @Nullable VersionBumpInfo[] infos, BulkWriteFailures failures) {
        rollback(entries.get(b).getValue(), infos);
        entries.subList(b + 1, entries.size()).forEach(entry -> entry.getValue()
                .forEach(item -> failures.recordUnprocessed(item.entity(), item.index())));
    }

    /**
     * Ordered writes stop at the first failure. So does any write in a transaction: the failure aborts the transaction, and
     * every later write in it would fail too.
     */
    private boolean stopsAtFirstFailure(InsertManyOptions options) {
        return options.driver().isOrdered() || inTransaction();
    }

    /**
     * @return true if writes through this datastore run in an active transaction
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected boolean inTransaction() {
        return false;
    }

    /**
     * Called before a write that can bump the entity's version or generate its id, so a session can undo both if its
     * transaction aborts.
     *
     * @param model  the entity's model
     * @param entity the entity about to be written
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected void recordWrite(EntityModel model, Object entity) {
    }

    private static <T> void rollback(List<Indexed<T>> batch, @Nullable VersionBumpInfo[] infos) {
        if (infos != null) {
            batch.forEach(item -> infos[item.index()].rollbackVersion());
        }
    }

    /**
     * After a list write: rolls back version bumps and clears generated ids on every entity that wasn't stored, so they can be
     * retried, then throws if anything wasn't stored.
     */
    private <T> void finishBulkWrite(List<T> entities, BitSet hadNullId, @Nullable VersionBumpInfo[] infos,
            BulkWriteFailures failures) {
        if (failures.hasFailures()) {
            // a server write error aborts a transaction; a version conflict doesn't
            resetNotStored(entities, hadNullId, infos, failures, inTransaction() && failures.hasServerErrors());
            failures.throwIfFailed();
        }
    }

    /**
     * When a list write fails partway with an error that says nothing about individual entities, the entities already known not
     * to be stored are still reset for retry, and attached to the error as a suppressed {@link MorphiaBulkWriteException}.
     */
    private <T> void abandonBulkWrite(List<T> entities, BitSet hadNullId, @Nullable VersionBumpInfo[] infos,
            BulkWriteFailures failures, RuntimeException e) {
        MorphiaBulkWriteException recorded = failures.toException();
        // a server or driver error aborts a transaction, so nothing in this write is stored; a client-side error doesn't
        boolean aborted = inTransaction() && e instanceof MongoException;
        if (recorded != null || aborted) {
            resetNotStored(entities, hadNullId, infos, failures, aborted);
        }
        if (recorded != null) {
            e.addSuppressed(recorded);
        }
    }

    /**
     * @param transactionAborted true if the write's transaction was aborted, so nothing in it is stored
     */
    private <T> void resetNotStored(List<T> entities, BitSet hadNullId, @Nullable VersionBumpInfo[] infos,
            BulkWriteFailures failures, boolean transactionAborted) {
        BitSet notStored = failures.notStored();
        if (transactionAborted) {
            notStored.set(0, entities.size());
        }
        // the same instance can appear twice in a list; if one occurrence was stored, its id and version are real
        Set<Object> stored = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = notStored.nextClearBit(0); i < entities.size(); i = notStored.nextClearBit(i + 1)) {
            stored.add(entities.get(i));
        }
        for (int i = notStored.nextSetBit(0); i >= 0; i = notStored.nextSetBit(i + 1)) {
            T entity = entities.get(i);
            if (stored.contains(entity)) {
                continue;
            }
            if (infos != null && infos[i] != null) {
                infos[i].rollbackVersion();
            }
            if (hadNullId.get(i)) {
                mapper.getEntityModel(entity.getClass()).getIdProperty().setValue(entity, null);
            }
        }
    }

    /**
     * @return the positions of the entities that have an id property with no value
     */
    private <T> BitSet nullIds(List<T> entities) {
        BitSet bits = new BitSet(entities.size());
        for (int i = 0; i < entities.size(); i++) {
            T entity = entities.get(i);
            PropertyModel idProperty = mapper.getEntityModel(entity.getClass()).getIdProperty();
            if (idProperty != null && idProperty.getValue(entity) == null) {
                bits.set(i);
            }
        }
        return bits;
    }

    private <T> void warnOnAlternateCollection(List<T> entities, InsertManyOptions options) {
        String alternate = options.collection();
        if (alternate != null && entities.stream().map(Object::getClass).distinct().count() > 1) {
            Sofia.logInsertManyAlternateCollection(alternate);
        }
    }

    private static <T> List<Indexed<T>> indexed(List<T> entities) {
        List<Indexed<T>> indexed = new ArrayList<>(entities.size());
        for (int i = 0; i < entities.size(); i++) {
            indexed.add(new Indexed<>(entities.get(i), i));
        }
        return indexed;
    }

    /**
     * Groups entities into one batch per collection and write concern, in the order each first appears.
     */
    private <T> Map<BatchKey, List<Indexed<T>>> groupByCollection(List<Indexed<T>> entities, InsertManyOptions options) {
        Map<BatchKey, List<Indexed<T>>> batches = new LinkedHashMap<>();
        for (Indexed<T> item : entities) {
            EntityModel model = mapper.getEntityModel(item.entity().getClass());
            String collection = options.collection() != null ? options.collection() : model.collectionName();
            WriteConcern concern = options.writeConcern() != null ? options.writeConcern() : model.writeConcern();
            batches.computeIfAbsent(new BatchKey(collection, concern), k -> new ArrayList<>())
                    .add(item);
        }
        return batches;
    }

    /**
     * A collection that encodes each document with its own class's codec, so one batch can mix entity classes. Built directly
     * rather than through {@link #configureCollection}, whose alternate-collection handling would drop that codec.
     */
    private MongoCollection<Object> batchCollection(BatchKey key) {
        if (batchDatabase == null) {
            batchDatabase = database.withCodecRegistry(fromRegistries(fromCodecs(new DispatchingCodec(codecRegistry)), codecRegistry));
        }
        MongoCollection<Object> collection = batchDatabase.getCollection(key.collection(), Object.class);
        return key.writeConcern() != null ? collection.withWriteConcern(key.writeConcern()) : collection;
    }

    @Override
    public <T> T merge(T entity) {
        return merge(entity, new InsertOneOptions());
    }

    @Override
    public <T> T merge(T entity, InsertOneOptions options) {
        EntityModel model = mapper.getEntityModel(entity.getClass());
        PropertyModel idProperty = model.getIdProperty();
        final Object id = idProperty != null ? idProperty.getValue(entity) : null;
        if (id == null) {
            throw new MissingIdException(entity.getClass());
        }

        VersionBumpInfo info = updateVersioning(model, entity);

        final Query<T> query = info.filter((Query<T>) find(entity.getClass()).filter(eq("_id", id)));

        UpdateResult execute;
        UpdateOptions updateOptions = new UpdateOptions()
                .writeConcern(options.writeConcern())
                .collection(options.collection())
                .bypassDocumentValidation(options.bypassDocumentValidation())
                .comment(options.driver().getComment());
        try {
            if (!options.unsetMissing()) {
                execute = query.update(updateOptions, set(entity));
            } else {
                MorphiaCodec morphiaCodec = (MorphiaCodec) codecRegistry.get(entity.getClass());
                var updates = ((MergingEncoder<T>) new MergingEncoder(query, morphiaCodec, mapper.getConfig()))
                        .encode(entity);
                execute = query.update(updateOptions, updates.toArray(new UpdateOperator[0]));
            }
        } catch (MongoWriteException e) {
            info.rollbackVersion();
            throw e;
        }
        // an unacknowledged write reports no counts and might not have landed yet, so there's nothing to check or read back
        if (!execute.wasAcknowledged()) {
            return entity;
        }
        if (execute.getMatchedCount() != 1) {
            if (info.versioned()) {
                info.rollbackVersion();
                throw new VersionMismatchException(entity.getClass(), id);
            }
            throw new UpdateException(Sofia.noMatchingDocuments());
        }

        T merged = (T) find(entity.getClass(), new FindOptions().limit(1).collection(options.collection()))
                .filter(eq("_id", id))
                .first();
        if (merged == null) {
            // deleted between the update and the read-back
            throw new DocumentNotFoundException(Sofia.noMatchingDocuments());
        }
        return merged;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Query<T> queryByExample(T example) {
        return queryFactory.createQuery(this, (Class<T>) example.getClass(), new FindOptions(), toDocument(example));
    }

    @Override
    public <T> void refresh(T entity) {
        Codec<T> refreshCodec = getRefreshCodec(entity);

        MongoCollection<?> collection = getCollection(entity.getClass());
        PropertyModel idField = mapper.getEntityModel(entity.getClass())
                .getIdProperty();
        if (idField == null) {
            throw new MappingException(Sofia.idRequired(entity.getClass().getName()));
        }

        Object id = idField.getValue(entity);
        if (id == null) {
            throw new MissingIdException(entity.getClass());
        }

        // read through operations so a session's refresh sees its own transaction's writes
        Document stored = operations.find(collection.withDocumentClass(Document.class), new Document("_id", id)).first();
        if (stored == null) {
            throw new DocumentNotFoundException(Sofia.refreshedDocumentNotFound(entity.getClass().getName(), String.valueOf(id)));
        }

        refreshCodec.decode(new DocumentReader(stored, mapper.getConversions()),
                DecoderContext.builder().checkedDiscriminator(true).build());
    }

    @Override
    public <T> T replace(T entity, ReplaceOptions options) {
        MongoCollection collection = configureCollection(options, getCollection(entity.getClass()));

        EntityModel entityModel = mapper.getEntityModel(entity.getClass());
        PropertyModel idProperty = entityModel.getIdProperty();
        Object id = idProperty != null ? idProperty.getValue(entity) : null;
        if (id == null) {
            throw new MissingIdException(entity.getClass());
        }
        VersionBumpInfo info = updateVersioning(entityModel, entity);

        try {
            Document filter = new Document("_id", id);
            info.filter(filter);
            entityModel.getShardKeys().forEach((property) -> {
                filter.put(property.getMappedName(), property.getValue(entity));
            });

            UpdateResult updateResult = operations.replaceOne(collection, entity, filter, options);

            // unacknowledged writes report no counts to check.  an identical replacement matches without modifying and an upsert
            // inserts without matching; neither is a failure
            if (updateResult.wasAcknowledged() && updateResult.getMatchedCount() != 1 && updateResult.getUpsertedId() == null) {
                if (info.versioned()) {
                    info.rollbackVersion();
                    throw new VersionMismatchException(entity.getClass(), id);
                } else if (!entityModel.getShardKeys().isEmpty()) {
                    throw new DocumentNotFoundException(noShardKeyMatch(entityModel.getShardKeys()
                            .stream().map(PropertyModel::getMappedName)
                            .collect(joining(", "))));
                } else {
                    throw new DocumentNotFoundException(noDocumentsUpdated(id));
                }
            }
        } catch (MongoWriteException e) {
            info.rollbackVersion();
            throw e;
        }
        return entity;
    }

    @Override
    public <T> List<T> replace(List<T> entities, ReplaceOptions options) {
        for (T entity : entities) {
            replace(entity, options);
        }

        return entities;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> List<T> save(List<T> entities, InsertManyOptions options) {
        if (entities.isEmpty()) {
            return List.of();
        }

        warnOnAlternateCollection(entities, options);

        // new entities go out in batches first; those with an id or a version are saved one at a time afterward
        List<Indexed<T>> batched = new ArrayList<>();
        List<Indexed<T>> individual = new ArrayList<>();
        for (Indexed<T> item : indexed(entities)) {
            EntityModel model = getMapper().getEntityModel(item.entity().getClass());
            PropertyModel idProperty = model.getIdProperty();
            if (idProperty != null && idProperty.getValue(item.entity()) != null || model.getVersionProperty() != null) {
                individual.add(item);
            } else {
                batched.add(item);
            }
        }

        BitSet hadNullId = nullIds(entities);
        BulkWriteFailures failures = new BulkWriteFailures(entities.size());
        // each individually saved entity's version before its save, so an aborted transaction can restore it
        VersionBumpInfo[] infos = new VersionBumpInfo[entities.size()];
        try {
            saveAll(batched, individual, options, failures, infos);
        } catch (RuntimeException e) {
            abandonBulkWrite(entities, hadNullId, infos, failures, e);
            throw e;
        }

        finishBulkWrite(entities, hadNullId, infos, failures);
        return entities;
    }

    private <T> void saveAll(List<Indexed<T>> batched, List<Indexed<T>> individual, InsertManyOptions options,
            BulkWriteFailures failures, VersionBumpInfo[] infos) {
        boolean stopped;
        try {
            stopped = insertBatches(groupByCollection(batched, options), options, failures, null);
        } catch (RuntimeException e) {
            individual.forEach(item -> failures.recordUnprocessed(item.entity(), item.index()));
            throw e;
        }

        InsertOneOptions insertOneOptions = new InsertOneOptions()
                .bypassDocumentValidation(options.bypassDocumentValidation())
                .collection(options.collection())
                .writeConcern(options.writeConcern());
        boolean stopAtFailure = stopsAtFirstFailure(options);
        Map<Object, VersionBumpInfo> snapshots = new IdentityHashMap<>();
        for (int i = 0; i < individual.size(); i++) {
            Indexed<T> item = individual.get(i);
            T entity = item.entity();
            if (stopped) {
                failures.recordUnprocessed(entity, item.index());
                continue;
            }
            // an instance listed more than once is restored to its version before the first save
            infos[item.index()] = snapshots.computeIfAbsent(entity, this::versionSnapshot);
            try {
                failures.recordSaved(save(getCollection(entity.getClass()), entity, insertOneOptions), item.index());
            } catch (MongoWriteException e) {
                failures.recordWriteFailure(entity, item.index(), e);
                stopped = stopAtFailure;
            } catch (VersionMismatchException e) {
                failures.recordException(entity, item.index(), e);
                stopped = stopAtFailure;
            } catch (RuntimeException e) {
                // this entity's outcome is unknown, but the ones after it were never sent
                individual.subList(i + 1, individual.size()).forEach(rest -> failures.recordUnprocessed(rest.entity(), rest.index()));
                throw e;
            }
        }
    }

    @Override
    public <T> T save(T entity, InsertOneOptions options) {
        save(getCollection(entity.getClass()), entity, options);
        return entity;
    }

    public void shardCollections() {
        var entities = getMapper().getMappedEntities()
                .stream().filter(m -> m.getAnnotation(ShardKeys.class) != null)
                .collect(Collectors.toList());

        operations.runCommand(new Document("enableSharding", database.getName()));

        entities.forEach(e -> {
            if (!shardCollection(e).containsKey("collectionsharded")) {
                throw new MappingException(Sofia.cannotShardCollection(getDatabase().getName(), e.collectionName()));
            }
        });
    }

    protected Document shardCollection(EntityModel model) {
        ShardKeys shardKeys = model.getAnnotation(ShardKeys.class);
        if (shardKeys != null) {
            final Document collstats = database.runCommand(new Document("collstats", model.collectionName()));
            if (collstats.getBoolean("sharded", false)) {
                LOG.debug("MongoCollection already exists and is sharded already; doing nothing. " + collstats);
            } else {
                ShardOptions options = shardKeys.options();

                Document command = new Document("shardCollection", format("%s.%s", getDatabase().getName(), model.collectionName()))
                        .append("unique", options.unique())
                        .append("presplitHashedZones", options.presplitHashedZones());
                var hashed = stream(shardKeys.value()).anyMatch(k -> k.type() == ShardKeyType.HASHED);
                if (hashed) {
                    if (options.numInitialChunks() != -1) {
                        command.append("numInitialChunks", options.numInitialChunks());
                    }
                }

                if (collstats.get("collation") != null) {
                    command.append("collation", new Document("locale", "simple"));
                }
                command.append("key", stream(shardKeys.value())
                        .map(k -> new Document(k.value(), queryForm(k.type())))
                        .reduce(new Document(), (a, m) -> {
                            a.putAll(m);
                            return a;
                        }));

                return operations.runCommand(command);
            }
        }
        return new Document();
    }

    private Object queryForm(ShardKeyType type) {
        switch (type) {
            case HASHED:
                return "hashed";
            case RANGED:
                return 1;
        }

        throw new IllegalStateException("Every shard key type should be handled.");
    }

    @Override
    public <T> T withSession(Function<MorphiaSession, T> body) {
        try (SessionDatastore session = new SessionDatastore(this, mongoClient.startSession())) {
            return body.apply(session);
        }
    }

    @Override
    public <T> T withSession(ClientSessionOptions options, Function<MorphiaSession, T> body) {
        try (SessionDatastore session = new SessionDatastore(this, mongoClient.startSession(options))) {
            return body.apply(session);
        }
    }

    @Override
    public <T> T withTransaction(MorphiaTransaction<T> body) {
        return doTransaction(new SessionDatastore(this, mongoClient.startSession()), body);
    }

    /**
     * @param morphiaSession the session
     * @param body           the transaction body
     * @param <T>            the type of the result
     * @return the result
     */
    @Nullable
    protected <T> T doTransaction(SessionDatastore morphiaSession, MorphiaTransaction<T> body) {
        try (morphiaSession) {
            return morphiaSession.withTransaction(() -> body.execute(morphiaSession));
        }
    }

    @Override
    public <T> T withTransaction(ClientSessionOptions options, MorphiaTransaction<T> transaction) {
        return doTransaction(new SessionDatastore(this, mongoClient.startSession(options)), transaction);
    }

    /**
     * @return the {@link InsertOneResult} or {@link UpdateResult} of the write
     */
    private <T> Object save(MongoCollection collection, T entity, InsertOneOptions options) {
        collection = configureCollection(options, collection);

        EntityModel entityModel = mapper.getEntityModel(entity.getClass());
        PropertyModel idProperty = entityModel.getIdProperty();
        Object id = idProperty != null ? idProperty.getValue(entity) : null;
        VersionBumpInfo info = updateVersioning(entityModel, entity);

        try {
            if (id == null || info.versioned() && info.newVersion() == 1) {
                return operations.insertOne(collection, entity, options);
            } else {
                ReplaceOptions updateOptions = new ReplaceOptions()
                        .bypassDocumentValidation(options.bypassDocumentValidation())
                        .upsert(!info.versioned());
                Document filter = new Document("_id", id);
                info.filter(filter);
                entityModel.getShardKeys().forEach((property) -> {
                    filter.put(property.getMappedName(), property.getValue(entity));
                });

                UpdateResult updateResult = operations.replaceOne(collection, entity, filter, updateOptions);

                if (info.versioned() && updateResult.wasAcknowledged() && updateResult.getModifiedCount() != 1) {
                    info.rollbackVersion();
                    throw new VersionMismatchException(entity.getClass(), id);
                }
                return updateResult;
            }
        } catch (MongoWriteException e) {
            if (info.versioned()) {
                info.rollbackVersion();
            }
            throw e;
        }
    }

    private <T> Codec<T> getRefreshCodec(T entity) {
        for (MorphiaCodecProvider codecProvider : morphiaCodecProviders) {
            Codec<T> refreshCodec = codecProvider.getRefreshCodec(entity, codecRegistry);
            if (refreshCodec != null) {
                return refreshCodec;
            }
        }
        throw new IllegalStateException(Sofia.noRefreshCodec(entity.getClass().getName()));
    }

    /**
     * Converts an entity (POJO) to a Document. A special field will be added to keep track of the class type.
     *
     * @param entity The POJO
     * @return the Document
     * @since 2.3
     */
    private Document toDocument(Object entity) {
        return DocumentWriter.encode(entity, this.getMapper(), this.getCodecRegistry());
    }

    /**
     * @return the codec registry
     */
    public CodecRegistry getCodecRegistry() {
        return codecRegistry;
    }

    /**
     * Applies configuration options to the collection
     *
     * @param <T>        the collection type
     * @param options    the options to apply
     * @param collection the collection to configure
     * @return the configured collection
     * @hidden
     * @morphia.internal
     */
    @NonNull
    @MorphiaInternal
    public <T> MongoCollection<T> configureCollection(CollectionConfiguration options, MongoCollection<T> collection) {
        if (options instanceof CollectionConfigurable) {
            collection = ((CollectionConfigurable<?>) options).prepare(collection, getDatabase());
        }
        if (options instanceof ReadConfigurable) {
            collection = ((ReadConfigurable<?>) options).prepare(collection);
        }
        if (options instanceof WriteConfigurable) {
            collection = ((WriteConfigurable<?>) options).configure(collection);
        }
        return collection;
    }

    /**
     * @return the entity's current version, to restore later; not a bump
     */
    private <T> VersionBumpInfo versionSnapshot(T entity) {
        PropertyModel versionProperty = mapper.getEntityModel(entity.getClass()).getVersionProperty();
        if (versionProperty == null) {
            return new VersionBumpInfo(entity);
        }
        Long current = (Long) versionProperty.getValue(entity);
        return new VersionBumpInfo(entity, versionProperty, current, current);
    }

    private <T> VersionBumpInfo updateVersioning(EntityModel entityModel, T entity) {
        recordWrite(entityModel, entity);
        PropertyModel versionProperty = entityModel.getVersionProperty();
        if (versionProperty != null) {
            Long value = (Long) versionProperty.getValue(entity);
            long updated = value == null ? 1 : value + 1;
            versionProperty.setValue(entity, updated);
            return new VersionBumpInfo(entity, versionProperty, value, updated);
        }

        return new VersionBumpInfo(entity);
    }

    public void enableDocumentValidation() {
        Sofia.logConfiguredOperation("Datastore#enableDocumentValidation()");
        for (EntityModel model : mapper.getMappedEntities()) {
            enableDocumentValidation(model);
        }
    }

    /**
     * @param model      internal
     * @param validation internal
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public void enableValidation(EntityModel model, Validation validation) {
        String collectionName = model.collectionName();
        try {
            getDatabase().runCommand(new Document("collMod", collectionName)
                    .append("validator", parse(validation.value()))
                    .append("validationLevel", validation.level().getValue())
                    .append("validationAction", validation.action().getValue()));
        } catch (MongoCommandException e) {
            if (e.getCode() == 26) {
                getDatabase().createCollection(collectionName,
                        new CreateCollectionOptions()
                                .validationOptions(new ValidationOptions()
                                        .validator(parse(validation.value()))
                                        .validationLevel(validation.level())
                                        .validationAction(validation.action())));
            } else {
                throw e;
            }
        }
    }

    public <T> void ensureIndexes(Class<T> type) {
        EntityModel model = mapper.getEntityModel(type);
        final IndexHelper indexHelper = new IndexHelper(mapper);
        if (model.getIdProperty() != null) {
            indexHelper.createIndex(getCollection(type), model);
        }
    }

    /**
     * @return the operations
     */
    public DatastoreOperations operations() {
        return operations;
    }

    protected MongoClient getMongoClient() {
        return mongoClient;
    }

    /**
     * @param operations the operations
     * @return this
     */
    protected MorphiaDatastore operations(DatastoreOperations operations) {
        this.operations = operations;
        return this;
    }

    private class CollectionOperations extends DatastoreOperations {
        @Override
        public <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline) {
            return (AggregateIterable<T>) collection.aggregate(pipeline);
        }

        @Override
        public <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline, Class<?> resultType) {
            return (AggregateIterable<T>) collection.aggregate(pipeline, resultType);
        }

        @Override
        public <T> ChangeStreamIterable<T> watch(MongoCollection<T> collection, List<Document> pipeline) {
            return collection.watch(pipeline);
        }

        @Override
        public <T> AggregateIterable<T> aggregate(MongoDatabase database, List<Document> pipeline, Class<T> resultType) {
            return database.aggregate(pipeline, resultType);
        }

        @Override
        public <T> long countDocuments(MongoCollection<T> collection, Document query, CountOptions options) {
            return collection.countDocuments(query, options);
        }

        @Override
        public <T> DeleteResult deleteMany(MongoCollection<T> collection, Document queryDocument, DeleteOptions options) {
            return collection.deleteMany(queryDocument, options);
        }

        @Override
        public <T> DeleteResult deleteOne(MongoCollection<T> collection, Document queryDocument, DeleteOptions options) {
            return collection.deleteOne(queryDocument, options);
        }

        @Override
        public <E> FindIterable<E> find(MongoCollection<E> collection, Document query) {
            return collection.find(query);
        }

        @Override
        public <T> T findOneAndDelete(MongoCollection<T> mongoCollection, Document queryDocument, FindAndDeleteOptions options) {
            return mongoCollection.findOneAndDelete(queryDocument, options);
        }

        @Override
        public <T> T findOneAndUpdate(MongoCollection<T> collection, Document query, Document update, ModifyOptions options) {
            return collection.findOneAndUpdate(query, update, options);
        }

        @Override
        public <T> InsertManyResult insertMany(MongoCollection<T> collection, List<T> list, InsertManyOptions options) {
            return collection.insertMany(list, options.driver());
        }

        @Override
        public <T> InsertOneResult insertOne(MongoCollection<T> collection, T entity, InsertOneOptions options) {
            return collection.insertOne(entity, options.driver());
        }

        @Override
        public <T> UpdateResult replaceOne(MongoCollection<T> collection, T entity, Document filter, ReplaceOptions options) {
            return collection.replaceOne(filter, entity, options);
        }

        @Override
        public Document runCommand(Document command) {
            return mongoClient
                    .getDatabase("admin")
                    .runCommand(command);
        }

        @Override
        public <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, Document updates,
                UpdateOptions options) {
            return collection.updateMany(query, updates, options);
        }

        @Override
        public <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options) {
            return collection.updateMany(query, updates, options);
        }

        @Override
        public <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, Document updates,
                UpdateOptions options) {
            return collection.updateOne(query, updates, options);
        }

        @Override
        public <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options) {
            return collection.updateOne(query, updates, options);
        }
    }

    /**
     * Defines the various operations the driver performs on behalf of a Datastore
     */
    public abstract static class DatastoreOperations {
        /**
         * @param collection the collection to aggregate
         * @param pipeline   the aggregation pipeline
         * @param <T>        the result type
         * @return the aggregate iterable
         * @hidden
         * @morphia.internal
         */
        public abstract <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline);

        /**
         * @param collection the collection to aggregate
         * @param pipeline   the aggregation pipeline
         * @param resultType the result type class
         * @param <T>        the result type
         * @return the aggregate iterable
         * @hidden
         * @morphia.internal
         */
        public abstract <T> AggregateIterable<T> aggregate(MongoCollection<?> collection, List<Document> pipeline, Class<?> resultType);

        /**
         * @param collection the collection to watch
         * @param pipeline   the stages to apply to the change events
         * @param <T>        the document type
         * @return the change stream
         * @hidden
         * @morphia.internal
         */
        public abstract <T> ChangeStreamIterable<T> watch(MongoCollection<T> collection, List<Document> pipeline);

        /**
         * @param database   the database to run a database-level aggregation on
         * @param pipeline   the aggregation pipeline
         * @param resultType the result type class
         * @param <T>        the result type
         * @return the aggregate iterable
         * @hidden
         * @morphia.internal
         */
        public abstract <T> AggregateIterable<T> aggregate(MongoDatabase database, List<Document> pipeline, Class<T> resultType);

        /**
         * Counts the number of documents in the collection according to the given options.
         * 
         * @param collection the collection to use
         * @param query      the query to use
         * @param options    the options to apply
         * @return the count of documents found
         * @param <T> the entity type
         */
        public abstract <T> long countDocuments(MongoCollection<T> collection, Document query, CountOptions options);

        /**
         * Removes all documents from the collection that match the given query filter. If no documents match, the collection is not
         * modified.
         * 
         * @param collection the collection to use
         * @param query      the query to use
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> DeleteResult deleteMany(MongoCollection<T> collection, Document query, DeleteOptions options);

        /**
         * Removes one document from the collection that match the given query filter. If no documents match, the collection is not
         * modified.
         * 
         * @param collection the collection to use
         * @param query      the query to use
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> DeleteResult deleteOne(MongoCollection<T> collection, Document query, DeleteOptions options);

        /**
         * Finds all documents in the collection.
         *
         * @param collection the collection to use
         * @param query      the query to use
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> FindIterable<T> find(MongoCollection<T> collection, Document query);

        /**
         * Atomically find a document and remove it.
         *
         * @param collection the collection to use
         * @param query      the query to use
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        @Nullable
        public abstract <T> T findOneAndDelete(MongoCollection<T> collection, Document query, FindAndDeleteOptions options);

        /**
         * Atomically find a document and update it.
         *
         * @param collection the collection to use
         * @param query      the query to use
         * @param update     the update to apply
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        @Nullable
        public abstract <T> T findOneAndUpdate(MongoCollection<T> collection, Document query, Document update, ModifyOptions options);

        /**
         * Inserts one or more documents.
         *
         * @param collection the collection to use
         * @param list       the entities to insert
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> InsertManyResult insertMany(MongoCollection<T> collection, List<T> list, InsertManyOptions options);

        /**
         * Inserts one document.
         *
         * @param collection the collection to use
         * @param entity     the entity to insert
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> InsertOneResult insertOne(MongoCollection<T> collection, T entity, InsertOneOptions options);

        /**
         * Replaces one document.
         *
         * @param collection the collection to use
         * @param entity     the entity to replace
         * @param filter     the filter to use
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> UpdateResult replaceOne(MongoCollection<T> collection, T entity, Document filter, ReplaceOptions options);

        /**
         * Runs a command on the server
         * 
         * @param command the command
         * @return the results
         */
        public abstract Document runCommand(Document command);

        /**
         * Updates one or more documents.
         *
         * @param collection the collection to use
         * @param query      the entity to replace
         * @param updates    the updates to apply
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, Document updates, UpdateOptions options);

        /**
         * Updates one or more documents.
         *
         * @param collection the collection to use
         * @param query      the entity to replace
         * @param updates    the updates to apply
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> UpdateResult updateMany(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options);

        /**
         * Updates one document.
         *
         * @param collection the collection to use
         * @param query      the entity to replace
         * @param updates    the updates to apply
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, Document updates, UpdateOptions options);

        /**
         * Updates one document.
         *
         * @param collection the collection to use
         * @param query      the entity to replace
         * @param updates    the updates to apply
         * @param options    the options to apply
         * @return the results
         * @param <T> the entity type
         */
        public abstract <T> UpdateResult updateOne(MongoCollection<T> collection, Document query, List<Document> updates,
                UpdateOptions options);

    }

    private static class NoDeleteResult extends DeleteResult {
        @Override
        public boolean wasAcknowledged() {
            return false;
        }

        @Override
        public long getDeletedCount() {
            return 0;
        }
    }

    private record BatchKey(String collection, @Nullable WriteConcern writeConcern) {
    }

    private record Indexed<T>(T entity, int index) {
    }

    @MorphiaInternal
    private static class VersionBumpInfo {
        private final Object entity;

        private final Long newVersion;

        private final Long oldVersion;

        private final PropertyModel versionProperty;

        <T> VersionBumpInfo(T entity) {
            newVersion = null;
            oldVersion = null;
            versionProperty = null;
            this.entity = entity;
        }

        <T> VersionBumpInfo(T entity, PropertyModel versionProperty, @Nullable Long oldVersion, Long newVersion) {
            this.entity = entity;
            this.newVersion = newVersion;
            this.oldVersion = oldVersion;
            this.versionProperty = versionProperty;
        }

        public void filter(Document filter) {
            if (versionProperty != null) {
                filter.put(versionProperty.getMappedName(), oldVersion());
            }
        }

        public Long oldVersion() {
            return oldVersion;
        }

        public <T> Query<T> filter(Query<T> query) {
            if (versionProperty != null) {
                query.filter(eq(versionProperty.getMappedName(), oldVersion()));
            }

            return query;
        }

        public Long newVersion() {
            return newVersion;
        }

        public void rollbackVersion() {
            if (versionProperty != null) {
                versionProperty.setValue(entity, oldVersion);
            }
        }

        public boolean versioned() {
            return versionProperty != null;
        }
    }
}

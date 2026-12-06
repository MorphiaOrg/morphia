package dev.morphia.query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.StringJoiner;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import com.mongodb.CursorType;
import com.mongodb.ExplainVerbosity;
import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.WriteConcern;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.Collation;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;

import dev.morphia.Datastore;
import dev.morphia.DeleteOptions;
import dev.morphia.ModifyOptions;
import dev.morphia.MorphiaDatastore;
import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.DecodeSession;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.filters.Filter;
import dev.morphia.query.internal.DeferredDecoding;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.sofia.Sofia;

import org.bson.BsonValue;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.morphia.mapping.codec.CodecHelper.coalesce;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static java.lang.String.format;
import static java.util.Arrays.asList;

/**
 * @param <T> the type
 * @morphia.internal
 * @hidden
 */
@SuppressWarnings({ "removal", "deprecation" })
@MorphiaInternal
public class MorphiaQuery<T> implements Query<T> {
    private static final Logger LOG = LoggerFactory.getLogger(MorphiaQuery.class);
    private final MorphiaDatastore datastore;
    private final FindOptions options;
    private final Class<T> type;
    private final Mapper mapper;
    @Nullable
    private final EntityModel model;
    private final List<Filter> filters = new ArrayList<>();
    private final Document seedQuery;
    private String collectionName;
    private MongoCollection<T> collection;

    private ValidationException invalid;

    private boolean validate = true;
    private FindOptions lastOptions;

    /**
     * @param datastore the datastore
     * @param type      the type to query against
     * @param options   the options to apply
     * @param query     the seed query. might be null.
     */
    protected MorphiaQuery(Datastore datastore, Class<T> type, FindOptions options, @Nullable Document query) {
        this.type = type;
        this.datastore = (MorphiaDatastore) datastore;
        this.seedQuery = query;
        this.options = options;
        mapper = this.datastore.getMapper();
        // a lazy reference's proxy class maps as its entity
        model = mapper.mapEntity(type);
    }

    // resolved on first use, so collection(String) can still change it, and an unmapped type can name one
    private MongoCollection<T> collection() {
        if (collection == null) {
            resolveCollection();
        }
        return collection;
    }

    private void resolveCollection() {
        if (options.collection() != null) {
            collection = datastore.getDatabase().getCollection(options.collection(), type);
            WriteConcern concern = model != null ? model.writeConcern() : null;
            if (concern != null) {
                collection = collection.withWriteConcern(concern);
            }
            collectionName = options.collection();
        } else {
            collection = datastore.getCollection(type);
            collectionName = collection.getNamespace().getCollectionName();
        }
    }

    @Override
    public Query<T> filter(Filter... additional) {
        for (Filter filter : additional) {
            filters.add(filter
                    .entityType(getEntityClass())
                    .isValidating(validate));
        }
        return this;
    }

    @Override
    public long count() {
        return count(new CountOptions());
    }

    @Override
    public long count(CountOptions options) {
        MongoCollection<T> collection = datastore.configureCollection(options, collection());
        return datastore.operations().countDocuments(collection, getQueryDocument(), options);
    }

    @Override
    public DeleteResult delete(DeleteOptions options) {
        MongoCollection<T> collection = datastore.configureCollection(options, collection());
        if (options.multi()) {
            return datastore.operations().deleteMany(collection, getQueryDocument(), options);
        } else {
            return datastore.operations().deleteOne(collection, getQueryDocument(), options);
        }
    }

    @Override
    public Query<T> disableValidation() {
        validate = false;
        return this;
    }

    @Override
    public Query<T> enableValidation() {
        validate = true;
        return this;
    }

    @Override
    public Map<String, Object> explain() {
        return explainable().explain();
    }

    @Override
    public Map<String, Object> explain(ExplainVerbosity verbosity) {
        return explainable().explain(verbosity);
    }

    private FindIterable<T> explainable() {
        // a copy, so a logged query's id survives: applying the options starts a new one
        FindOptions explained = options.copy();
        explained.disableValidation(!isValidate());
        return explained.apply(iterable(explained, collection()), mapper, type);
    }

    @Override
    public String getLoggedQuery() {
        if (lastOptions != null && lastOptions.isLogQuery()) {
            String json = "{}";
            Document filter = new Document("command.comment", Sofia.loggedQuery(lastOptions.queryLogId()));
            Document first = datastore.getDatabase()
                    .getCollection("system.profile")
                    .find(filter, Document.class)
                    .projection(new Document("command.filter", 1))
                    .first();
            if (first != null) {
                Document command = (Document) first.get("command");
                filter = (Document) command.get("filter");
                if (filter != null) {
                    json = filter.toJson(datastore.getCodecRegistry().get(Document.class));
                }
            }
            return json;
        } else {
            throw new IllegalStateException(Sofia.queryNotLogged());
        }
    }

    @Override
    public T findAndDelete(FindAndDeleteOptions options) {
        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection());
        if (DeferredDecoding.required(datastore)) {
            return DeferredDecoding.decode(mongoCollection.getCodecRegistry(), mongoCollection.getDocumentClass(),
                    datastore.operations().findOneAndDelete(DeferredDecoding.raw(mongoCollection), getQueryDocument(), options));
        }
        return datastore.operations().findOneAndDelete(mongoCollection, getQueryDocument(), options);
    }

    @Override
    public T first() {
        try (MongoCursor<T> it = iterator(options.copy().limit(1))) {
            return it.tryNext();
        }
    }

    public Class<T> getEntityClass() {
        return type;
    }

    @Override
    public T modify(ModifyOptions options, UpdateOperator first, UpdateOperator... updates) {
        EntityModel entityModel = mapper.getEntityModel(getEntityClass());

        Operations value = new Operations(datastore, entityModel, coalesce(first, updates), validate);

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection());
        if (DeferredDecoding.required(datastore)) {
            return DeferredDecoding.decode(mongoCollection.getCodecRegistry(), mongoCollection.getDocumentClass(),
                    datastore.operations().findOneAndUpdate(DeferredDecoding.raw(mongoCollection), toDocument(),
                            value.toDocument(datastore), options));
        }
        return datastore.operations().findOneAndUpdate(mongoCollection, toDocument(), value.toDocument(datastore), options);
    }

    @MorphiaInternal
    public boolean isValidate() {
        return validate;
    }

    @Override
    public MorphiaCursor<T> iterator() {
        return iterator(options);
    }

    private MorphiaCursor<T> iterator(FindOptions options) {
        // projected documents decode to partial entities, which must not be handed out later as the full entity
        DecodeSession session = options.returnsPartialDocuments()
                ? DecodeSession.forPartialResults(datastore.getMapper().getConfig())
                : DecodeSession.forConfig(datastore.getMapper().getConfig());
        if (DeferredDecoding.required(datastore)) {
            return new MorphiaCursor<>(session,
                    () -> DeferredDecoding.cursor(prepareCursor(options, DeferredDecoding.raw(collection())),
                            collection().getCodecRegistry(), collection().getDocumentClass()));
        }
        return new MorphiaCursor<>(session, () -> prepareCursor(options, collection()));
    }

    @Override
    public Stream<T> stream() {
        Spliterator<T> spliterator = Spliterators.spliteratorUnknownSize(iterator(), 0);
        return StreamSupport.stream(spliterator, false);
    }

    /**
     * Converts the query to a Document and updates for any discriminator values as my be necessary
     *
     * @return the query
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public Document toDocument() {
        return getQueryDocument();
    }

    @Override
    public UpdateResult update(UpdateOptions options, UpdateOperator... updates) {
        if (invalid != null) {
            throw invalid;
        }
        Class<T> entityClass = getEntityClass();
        EntityModel entityModel = !entityClass.equals(Document.class) ? mapper.getEntityModel(entityClass) : null;
        Operations operations = new Operations(datastore, entityModel, asList(updates), isValidate());
        Document updateOperations = operations.toDocument(datastore);

        final Document queryObject = toDocument();
        // A Document query has no entity model, so no discriminator to upsert.
        if (options.isUpsert() && entityModel != null && entityModel.useDiscriminator()) {
            queryObject.put(entityModel.discriminatorKey(), entityModel.discriminator());
        }

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection());

        return options.multi() ? datastore.operations().updateMany(mongoCollection, queryObject, updateOperations, options)
                : datastore.operations().updateOne(mongoCollection, queryObject, updateOperations, options);
    }

    @Override
    public UpdateResult update(UpdateOptions options, Stage first, Stage... stages) {
        if (invalid != null) {
            throw invalid;
        }
        var updateOperations = coalesce(first, stages)
                .stream()
                .map(update -> {
                    DocumentWriter writer = new DocumentWriter(datastore.getMapper().getConfig());
                    Codec codec = datastore.getCodecRegistry().get(update.getClass());
                    codec.encode(writer, update, EncoderContext.builder().build());
                    return writer.getDocument();
                })
                .collect(Collectors.toList());
        final Document queryObject = toDocument();

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection());
        return options.multi()
                ? datastore.operations().updateMany(mongoCollection, queryObject, updateOperations, options)
                : datastore.operations().updateOne(mongoCollection, queryObject, updateOperations, options);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, validate, getCollectionName());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MorphiaQuery)) {
            return false;
        }
        final MorphiaQuery<?> query20 = (MorphiaQuery<?>) o;
        return validate == query20.validate
                && Objects.equals(type, query20.type)
                && Objects.equals(getCollectionName(), query20.getCollectionName());
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", MorphiaQuery.class.getSimpleName() + "[", "]")
                .add("clazz=" + type.getSimpleName())
                .add("query=" + getQueryDocument())
                .toString();
    }

    private String getCollectionName() {
        collection();
        return collectionName;
    }

    @NonNull
    private <E> FindIterable<E> iterable(FindOptions findOptions, MongoCollection<E> collection) {
        final Document query = toDocument();

        if (LOG.isTraceEnabled()) {
            LOG.trace(format("Running query(%s) : %s, options: %s,", getCollectionName(), query, findOptions));
        }

        MongoCollection<E> updated = datastore.configureCollection(findOptions, collection);

        return datastore.operations().find(updated, query);
    }

    @SuppressWarnings("ConstantConditions")
    private <E> MongoCursor<E> prepareCursor(FindOptions options, MongoCollection<E> collection) {
        Document oldProfile = null;
        lastOptions = options;
        if (options.isLogQuery()) {
            oldProfile = datastore.getDatabase().runCommand(new Document("profile", 2).append("slowms", 0));
        }
        options.disableValidation(!isValidate());
        try {
            return options
                    .apply(iterable(options, collection), mapper, type)
                    .iterator();
        } finally {
            if (options.isLogQuery()) {
                datastore.getDatabase().runCommand(new Document("profile", oldProfile.get("was"))
                        .append("slowms", oldProfile.get("slowms"))
                        .append("sampleRate", oldProfile.get("sampleRate")));
            }

        }
    }

    private Document getQueryDocument() {
        if (invalid != null) {
            throw invalid;
        }
        try {
            DocumentWriter writer = new DocumentWriter(mapper.getConfig(), seedQuery);
            document(writer, () -> {
                EncoderContext context = EncoderContext.builder().build();
                for (Filter filter : filters) {
                    Codec codec = datastore.getCodecRegistry().get(filter.getClass());
                    codec.encode(writer, filter, context);
                }
            });

            Document query = writer.getDocument();
            if (model != null) {
                addDiscriminators(model, query);
            }

            return query;
        } catch (ValidationException e) {
            invalid = e;
            throw e;
        }

    }

    /**
     * Limits a query on a type that stores its discriminator to that type and, if polymorphic queries are enabled, its
     * subtypes, unless the query already selects by id or by discriminator. Without polymorphic queries, a type that's
     * the only one mapped to its collection gets no filter, as in 2.x (#2833): every document there is its own, and the
     * filter would only exclude documents stored without a discriminator and need the key indexed.
     */
    private void addDiscriminators(EntityModel model, Document query) {
        if (model.useDiscriminator() && !query.containsKey("_id") && !query.containsKey(model.discriminatorKey())) {
            boolean polymorphic = mapper.getConfig().enablePolymorphicQueries();
            if (polymorphic || mapper.isSharedCollection(model.collectionName())) {
                query.put(model.discriminatorKey(), new Document("$in", model.discriminatorValues(polymorphic)));
            }
        }
    }

    /**
     * @return the options this query's find runs with
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public FindOptions options() {
        return options;
    }

    @Override
    public Query<T> collection(String collection) {
        options.collection(collection);
        this.collection = null;
        return this;
    }

    @Override
    public Projection<T> projection() {
        return options.projection(this);
    }

    @Override
    public Query<T> allowDiskUse(Boolean allowDiskUse) {
        options.allowDiskUse(allowDiskUse);
        return this;
    }

    @Override
    public Query<T> batchSize(int batchSize) {
        options.batchSize(batchSize);
        return this;
    }

    @Override
    public Query<T> collation(Collation collation) {
        options.collation(collation);
        return this;
    }

    @Override
    public Query<T> comment(String comment) {
        options.comment(comment);
        return this;
    }

    @Override
    public Query<T> comment(BsonValue comment) {
        options.comment(comment);
        return this;
    }

    @Override
    public Query<T> cursorType(CursorType cursorType) {
        options.cursorType(cursorType);
        return this;
    }

    @Override
    public Query<T> hint(Document hint) {
        options.hint(hint);
        return this;
    }

    @Override
    public Query<T> hint(String hint) {
        options.hintString(hint);
        return this;
    }

    @Override
    public Query<T> hintString(String hint) {
        options.hintString(hint);
        return this;
    }

    @Override
    public Query<T> let(Document variables) {
        options.let(variables);
        return this;
    }

    @Override
    public Query<T> limit(int limit) {
        options.limit(limit);
        return this;
    }

    @Override
    public Query<T> logQuery() {
        options.logQuery();
        return this;
    }

    @Override
    public Query<T> max(Document max) {
        options.max(max);
        return this;
    }

    @Override
    public Query<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit) {
        options.maxAwaitTime(maxAwaitTime, timeUnit);
        return this;
    }

    @Override
    public Query<T> maxTime(long maxTime, TimeUnit timeUnit) {
        options.maxTime(maxTime, timeUnit);
        return this;
    }

    @Override
    public Query<T> min(Document min) {
        options.min(min);
        return this;
    }

    @Override
    public Query<T> noCursorTimeout(boolean noCursorTimeout) {
        options.noCursorTimeout(noCursorTimeout);
        return this;
    }

    @Override
    public Query<T> partial(boolean partial) {
        options.partial(partial);
        return this;
    }

    @Override
    public Query<T> readConcern(ReadConcern readConcern) {
        options.readConcern(readConcern);
        return this;
    }

    @Override
    public Query<T> readPreference(ReadPreference readPreference) {
        options.readPreference(readPreference);
        return this;
    }

    @Override
    public Query<T> returnKey(boolean returnKey) {
        options.returnKey(returnKey);
        return this;
    }

    @Override
    public Query<T> showRecordId(boolean showRecordId) {
        options.showRecordId(showRecordId);
        return this;
    }

    @Override
    public Query<T> skip(int skip) {
        options.skip(skip);
        return this;
    }

    @Override
    public Query<T> sort(Sort... sorts) {
        options.sort(sorts);
        return this;
    }

    @Override
    public Query<T> sort(Document sort) {
        options.sort(sort);
        return this;
    }

    @Override
    public Query<T> sort(Meta meta) {
        options.sort(meta);
        return this;
    }

    @Override
    public Query<T> sort(Meta meta, Sort... sorts) {
        options.sort(meta, sorts);
        return this;
    }

    @Override
    public Query<T> timeoutMode(TimeoutMode timeoutMode) {
        options.timeoutMode(timeoutMode);
        return this;
    }
}

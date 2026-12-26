package dev.morphia.query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.StringJoiner;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import com.mongodb.ExplainVerbosity;
import com.mongodb.WriteConcern;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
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

import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.morphia.mapping.codec.CodecHelper.coalesce;
import static dev.morphia.mapping.codec.CodecHelper.document;
import static java.lang.String.format;
import static java.util.Arrays.asList;
import static java.util.stream.Collectors.toList;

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
    @Nullable
    private String loggedQuery;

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
        MongoCollection<T> collection = datastore.configureCollection(options, this.collection);
        return datastore.operations().countDocuments(collection, getQueryDocument(), options);
    }

    @Override
    public DeleteResult delete(DeleteOptions options) {
        MongoCollection<T> collection = datastore.configureCollection(options, this.collection);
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
        return explained.apply(iterable(explained, collection), mapper, type);
    }

    @Override
    public String getLoggedQuery() {
        if (lastOptions != null && lastOptions.isLogQuery()) {
            return loggedQuery;
        } else {
            throw new IllegalStateException(Sofia.queryNotLogged());
        }
    }

    @Override
    public T findAndDelete(FindAndDeleteOptions options) {
        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection);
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

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection);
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

    /**
     * @return true if the documents read are stored as this type or a supertype of it, so an entity decoded from them can
     *         be keyed under the collection they come from. A model read from another type's collection is not that type,
     *         and must not be found by a reference to it.
     */
    private boolean readsOwnCollection() {
        for (EntityModel m = model; m != null; m = m.getSuperClass()) {
            if (collectionName.equals(m.collectionName())) {
                return true;
            }
        }
        return false;
    }

    private MorphiaCursor<T> iterator(FindOptions options) {
        // projected documents decode to partial entities, which must not be handed out later as the full entity
        DecodeSession session = (options.returnsPartialDocuments()
                ? DecodeSession.forPartialResults(datastore.getMapper().getConfig())
                : DecodeSession.forConfig(datastore.getMapper().getConfig()))
                .readingFrom(readsOwnCollection() ? collectionName : null);
        if (DeferredDecoding.required(datastore)) {
            return new MorphiaCursor<>(session,
                    () -> DeferredDecoding.cursor(prepareCursor(options, DeferredDecoding.raw(collection)),
                            collection.getCodecRegistry(), collection.getDocumentClass()));
        }
        return new MorphiaCursor<>(session, () -> prepareCursor(options, collection));
    }

    @Override
    public Stream<T> stream() {
        // the driver closes a cursor of its own accord only once it is exhausted, so a stream that stops early would
        // leave the server cursor open until the server times it out
        MorphiaCursor<T> cursor = iterator();
        Spliterator<T> spliterator = Spliterators.spliteratorUnknownSize(cursor, 0);
        return StreamSupport.stream(spliterator, false)
                .onClose(cursor::close);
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

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection);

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
                .collect(toList());
        final Document queryObject = toDocument();

        MongoCollection<T> mongoCollection = datastore.configureCollection(options, collection);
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
        return collectionName;
    }

    @NonNull
    private <E> FindIterable<E> iterable(FindOptions findOptions, MongoCollection<E> collection) {
        return iterable(findOptions, collection, toDocument());
    }

    @NonNull
    private <E> FindIterable<E> iterable(FindOptions findOptions, MongoCollection<E> collection, Document query) {

        if (LOG.isTraceEnabled()) {
            LOG.trace(format("Running query(%s) : %s, options: %s,", getCollectionName(), query, findOptions));
        }

        MongoCollection<E> updated = datastore.configureCollection(findOptions, collection);

        return datastore.operations().find(updated, query);
    }

    private <E> MongoCursor<E> prepareCursor(FindOptions options, MongoCollection<E> collection) {
        lastOptions = options;
        // encoded once: a filter can hold a value that can only be read once, such as a single-pass Iterable
        Document query = toDocument();
        loggedQuery = null;
        if (options.isLogQuery()) {
            // to BSON first, so the logged filter and the one sent come from a single read of such a value. it's the filter
            // as Morphia sends it; reading it back from the profiler would change the server-wide profiling settings
            // with the collection's registry, as the driver encodes it: it carries the client's settings, such as its UUID
            // representation
            CodecRegistry registry = collection.getCodecRegistry();
            query = new Document(query.toBsonDocument(Document.class, registry));
            loggedQuery = query.toJson(registry.get(Document.class));
        }
        options.disableValidation(!isValidate());
        return options
                .apply(iterable(options, collection, query), mapper, type)
                .iterator();
    }

    private Document getQueryDocument() {
        if (invalid != null) {
            throw invalid;
        }
        try {
            DocumentWriter writer = new DocumentWriter(mapper.getConfig(), seedQuery, true);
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
        if (model.useDiscriminator() && !selects(query, "_id") && !selects(query, model.discriminatorKey())) {
            boolean polymorphic = mapper.getConfig().enablePolymorphicQueries();
            if (polymorphic || mapper.isSharedCollection(model.collectionName())) {
                query.put(model.discriminatorKey(), new Document("$in", model.discriminatorValues(polymorphic)));
            }
        }
    }

    /**
     * @return true if the query constrains the key at its root, or in a root {@code $and} clause, where clashing clauses on one
     *         field are moved
     */
    private static boolean selects(Document query, String key) {
        return query.containsKey(key) || query.get("$and") instanceof List<?> clauses
                && clauses.stream().anyMatch(clause -> clause instanceof Document document && document.containsKey(key));
    }

}

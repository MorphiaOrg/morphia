package dev.morphia.mapping.codec.references;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.mongodb.DBRef;
import com.mongodb.client.MongoCursor;
import com.mongodb.lang.NonNull;
import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.PostPersist;
import dev.morphia.annotations.PrePersist;
import dev.morphia.annotations.Reference;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.codec.DecodeSession;
import dev.morphia.mapping.codec.ObjectCodec;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyHandler;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.codec.pojo.TypeData;
import dev.morphia.mapping.codec.reader.DocumentReader;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.mapping.lazy.proxy.ReferenceException;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks;
import dev.morphia.query.QueryException;
import dev.morphia.sofia.Sofia;

import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.BsonReader;
import org.bson.BsonType;
import org.bson.BsonWriter;
import org.bson.Document;
import org.bson.codecs.BsonTypeClassMap;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecConfigurationException;
import org.bson.codecs.configuration.CodecRegistry;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.description.ByteCodeElement;
import net.bytebuddy.description.modifier.Visibility;
import net.bytebuddy.dynamic.DynamicType.Builder;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy.Default;
import net.bytebuddy.implementation.InvocationHandlerAdapter;
import net.bytebuddy.matcher.ElementMatcher.Junction;
import net.bytebuddy.matcher.ElementMatchers;

import static dev.morphia.mapping.codec.CodecHelper.document;
import static dev.morphia.query.filters.Filters.eq;
import static dev.morphia.query.filters.Filters.in;
import static java.lang.String.format;

/**
 * @hidden
 * @morphia.internal
 */
@SuppressWarnings({ "unchecked", "removal" })
@MorphiaInternal
public class ReferenceCodec extends BaseReferenceCodec<Object> implements PropertyHandler {
    private static final String FIELD_INVOCATION_HANDLER = "handler";

    private final Reference annotation;
    private final BsonTypeClassMap bsonTypeClassMap = new BsonTypeClassMap();
    private final Mapper mapper;
    private final ClassLoader classLoader;
    /**
     * Proxy factories by property model. A session builds its own codecs, but it shares its datastore's mapper and so
     * its property models, so keying on the model generates each proxy class once per mapping rather than once per
     * session. The keys are weak so a discarded mapper's models, and their proxy classes, can still be collected.
     */
    private static final Map<PropertyModel, ProxyFactory> PROXY_FACTORIES = Collections.synchronizedMap(new WeakHashMap<>());
    private MorphiaDatastore datastore;
    @Nullable
    private volatile ProxyFactory proxyFactory;

    /**
     * Creates a codec
     *
     * @param datastore
     * @param propertyModel the reference property
     */
    public ReferenceCodec(MorphiaDatastore datastore, PropertyModel propertyModel) {
        super(datastore, propertyModel);
        this.datastore = datastore;
        this.classLoader = datastore.getClassLoader();
        this.mapper = datastore.getMapper();
        annotation = getReferenceAnnotation(propertyModel);
    }

    /**
     * Decodes an ID value
     *
     * @param datastore      the Datastore to use
     * @param decode         the value to decode
     * @param decoderContext the decoder context
     * @return the decoded value
     */
    @NonNull
    public static Object processId(MorphiaDatastore datastore, Object decode, DecoderContext decoderContext) {
        Object id = decode;
        if (id instanceof Iterable) {
            Iterable<?> iterable = (Iterable<?>) id;
            List<Object> ids = new ArrayList<>();
            for (Object o : iterable) {
                ids.add(processId(datastore, o, decoderContext));
            }
            id = ids;
        } else if (id instanceof Document) {
            Document document = (Document) id;
            if (document.containsKey("$ref")) {
                id = processId(datastore, new DBRef(document.getString("$db"), document.getString("$ref"), document.get("$id")),
                        decoderContext);
            } else if (document.get(datastore.getMapper().getConfig().discriminatorKey()) instanceof String discriminator) {
                // the configured key rather than the id type's: the decode session reads its id keys with ObjectCodec, which
                // uses it too, and the two must agree for a reference back to the entity being decoded to close the cycle
                try {
                    id = datastore.getCodecRegistry()
                            .get(datastore.getMapper().getClass(discriminator))
                            .decode(new DocumentReader(document, datastore.getMapper().getConversions()), decoderContext);
                } catch (CodecConfigurationException e) {
                    throw new MappingException(Sofia.cannotFindTypeInDocument(), e);
                }

            }
        } else if (id instanceof DBRef) {
            DBRef ref = (DBRef) id;
            Object refId = ref.getId();
            if (refId instanceof Document) {
                refId = ObjectCodec.forIds(datastore.getCodecRegistry())
                        .decode(new DocumentReader((Document) refId, datastore.getMapper().getConversions()), decoderContext);
            }
            id = new DBRef(ref.getDatabaseName(), ref.getCollectionName(), refId);
        }
        return id;
    }

    @Nullable
    @Override
    public Object decode(BsonReader reader, DecoderContext decoderContext) {
        BsonType type = reader.getCurrentBsonType();
        CodecRegistry registry = getDatastore().getCodecRegistry();
        // a UUID must be read as the decode session reads its id keys, not as a Binary
        Codec<?> codec = type == BsonType.BINARY ? ObjectCodec.forIds(registry) : registry.get(bsonTypeClassMap.get(type));
        Object decode = codec.decode(reader, decoderContext);
        decode = processId(getDatastore(), decode, decoderContext);
        return fetch(decode);
    }

    @Override
    @Nullable
    public Object encode(Object value) {
        try {
            DocumentWriter writer = new DocumentWriter(mapper.getConfig());
            document(writer, () -> {
                writer.writeName("ref");
                encode(writer, value, EncoderContext.builder().build());
            });
            return writer.getDocument().get("ref");
        } catch (ReferenceException e) {
            Reference refAnn = getPropertyModel().getAnnotation(Reference.class);
            if (refAnn != null && refAnn.ignoreMissing()) {
                return null;
            } else {
                throw e;
            }

        }
    }

    @Override
    public void encode(BsonWriter writer, @Nullable Object instance, EncoderContext encoderContext) {
        Object idValue = collectIdValues(instance);

        if (idValue != null) {
            final Codec codec = getDatastore().getCodecRegistry().get(idValue.getClass());
            codec.encode(writer, idValue, encoderContext);
        } else if (getReferenceAnnotation(getPropertyModel()).ignoreMissing() || instance == null) {
            writer.writeNull();
        } else {
            throw new ReferenceException(Sofia.noIdForReference());
        }
    }

    @Override
    public Class getEncoderClass() {
        TypeData type = getTypeData();
        List typeParameters = type.getTypeParameters();
        if (!typeParameters.isEmpty()) {
            type = (TypeData) typeParameters.get(typeParameters.size() - 1);
        }
        return type.getType();
    }

    @Nullable
    private Object collectIdValues(@Nullable Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Collection) {
            return ((Collection<?>) value).stream()
                    .map(o -> collectIdValues(o))
                    .collect(Collectors.toCollection(ArrayList::new));
        } else if (value instanceof Map) {
            final Map<Object, Object> ids = new LinkedHashMap<>();
            Map<Object, Object> map = (Map<Object, Object>) value;
            for (Map.Entry<Object, Object> o : map.entrySet()) {
                ids.put(o.getKey(), collectIdValues(o.getValue()));
            }
            return ids;
        } else if (value.getClass().isArray()) {
            return Arrays.stream((Object[]) value)
                    .map(o -> collectIdValues(o))
                    .collect(Collectors.toCollection(ArrayList::new));
        } else {
            return encodeId(value);
        }
    }

    private <T> T createProxy(Supplier<Object> loader, List<Object> ids, Class<?> referenceType) {
        ProxyFactory factory = proxyFactory();
        try {
            Object proxy = (Object) factory.constructor().invokeExact();
            factory.handlerSetter().invokeExact(proxy, (InvocationHandler) new ReferenceProxy(loader, ids, referenceType));
            return (T) proxy;
        } catch (Error e) {
            throw e;
        } catch (Throwable e) {
            throw new MappingException(e.getMessage(), e);
        }
    }

    /**
     * The proxy type depends only on the property, so the class and its handles are resolved once per property model,
     * on the first lazy decode, and shared by every codec built for that model.
     */
    private ProxyFactory proxyFactory() {
        ProxyFactory factory = proxyFactory;
        if (factory == null) {
            factory = PROXY_FACTORIES.computeIfAbsent(getPropertyModel(), model -> makeProxyFactory());
            proxyFactory = factory;
        }
        return factory;
    }

    private ProxyFactory makeProxyFactory() {
        try {
            Class<?> proxyClass = makeProxy();
            Constructor<?> constructor = proxyClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            Field field = proxyClass.getDeclaredField(FIELD_INVOCATION_HANDLER);
            field.setAccessible(true);
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            return new ProxyFactory(
                    lookup.unreflectConstructor(constructor).asType(MethodType.methodType(Object.class)),
                    lookup.unreflectSetter(field).asType(MethodType.methodType(void.class, Object.class, InvocationHandler.class)));
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            throw new MappingException(e.getMessage(), e);
        }
    }

    /**
     * Encodes a value
     *
     * @param value the value to encode
     * @return the encoded value
     */
    @Nullable
    private Object encodeId(Object value) {
        Object idValue;
        final String valueCollectionName;
        idValue = mapper.getId(value);
        if (idValue == null && !annotation.ignoreMissing()) {
            if (!mapper.isMappable(value.getClass())) {
                return value;
            }
            throw new QueryException("No ID value found on referenced entity.  Save referenced entities before defining references to"
                    + " them.");
        }
        valueCollectionName = mapper.getEntityModel(value.getClass()).collectionName();

        if (!annotation.idOnly()) {
            idValue = new DBRef(valueCollectionName, idValue);
        }
        return idValue;
    }

    private <T> Class<T> makeProxy() {
        PropertyModel propertyModel = getPropertyModel();
        Class<?> type = propertyModel.getType();
        Builder<?> builder = new ByteBuddy()
                .subclass(type)
                .implement(MorphiaProxy.class)
                .name(format("%s$%s$$ReferenceProxy", propertyModel.getEntityModel().getName(), propertyModel.getName()));

        Junction<ByteCodeElement> matcher = ElementMatchers.isDeclaredBy(type);
        if (!type.isInterface()) {
            type = type.getSuperclass();
            while (type != null && !type.equals(Object.class)) {
                matcher = matcher.or(ElementMatchers.isDeclaredBy(type));
                type = type.getSuperclass();
            }
        }

        return (Class<T>) builder
                .invokable(matcher.or(ElementMatchers.isDeclaredBy(MorphiaProxy.class)))
                .intercept(InvocationHandlerAdapter.toField(FIELD_INVOCATION_HANDLER))
                .defineField(FIELD_INVOCATION_HANDLER, InvocationHandler.class, Visibility.PRIVATE)
                .make()
                .load(classLoader, Default.WRAPPER)
                .getLoaded();
    }

    @Nullable
    private Object lookupInSession(Object id, EntityModel entityModel) {
        DecodeSession session = DecodeSession.current();
        if (session == null) {
            return null;
        }
        String collection = id instanceof DBRef
                ? ((DBRef) id).getCollectionName()
                : entityModel.collectionName();
        Object lookupId = id instanceof DBRef ? ((DBRef) id).getId() : id;
        return session.lookup(collection, lookupId);
    }

    /**
     * Returns a map of stripped-id → cached entity for each id in rawIds that is present
     * in the current session. Ids not yet in the session are absent from the result.
     */
    private Map<RefKey, Object> partialSessionLookup(List<?> rawIds, EntityModel entityModel) {
        DecodeSession session = DecodeSession.current();
        if (session == null) {
            return Map.of();
        }
        Map<RefKey, Object> hits = new LinkedHashMap<>();
        for (Object id : rawIds) {
            RefKey key = RefKey.of(id, entityModel);
            Object cached = session.lookup(key.collection(), key.id());
            if (cached != null) {
                hits.put(key, cached);
            }
        }
        return hits;
    }

    @Nullable
    private Object fetch(Object value) {
        boolean lazy = annotation.lazy();
        boolean ignoreMissing = annotation.ignoreMissing();
        EntityModel entityModel = getEntityModelForField();
        final Class<?> type = getPropertyModel().getType();

        if (List.class.isAssignableFrom(type) || type.isArray()) {
            List<?> rawIds = (List<?>) value;
            List<?> preDecoded = decodeEmbeddedEntities(rawIds);
            if (!preDecoded.isEmpty()) {
                return preDecoded;
            }
            List<Object> ids = stripDbRefs(rawIds);
            Supplier<Object> loader = () -> fetchCollectionMerged(rawIds, entityModel, ignoreMissing);
            return lazy ? createProxy(loader, ids, entityModel.getType()) : loader.get();

        } else if (Set.class.isAssignableFrom(type)) {
            List<?> rawIds = (List<?>) value;
            List<?> preDecoded = decodeEmbeddedEntities(rawIds);
            if (!preDecoded.isEmpty()) {
                return new LinkedHashSet<>(preDecoded);
            }
            List<Object> ids = stripDbRefs(rawIds);
            Supplier<Object> loader = () -> new LinkedHashSet<>(fetchCollectionMerged(rawIds, entityModel, ignoreMissing));
            return lazy ? createProxy(loader, ids, entityModel.getType()) : loader.get();

        } else if (Map.class.isAssignableFrom(type)) {
            Map<Object, Object> rawMap = (Map<Object, Object>) value;
            Class<?> keyType = getTypeData().getTypeParameters().get(0).getType();
            Map<Object, Object> ids = new LinkedHashMap<>();
            for (Entry<Object, Object> entry : rawMap.entrySet()) {
                // decode() reads the ids of a list this way, but leaves those in a map as they are stored
                ids.put(mapper.getConversions().convert(entry.getKey(), keyType),
                        processId(datastore, entry.getValue(), DecoderContext.builder().build()));
            }
            List<Object> idList = stripDbRefs(new ArrayList<>(ids.values()));
            Supplier<Object> loader = () -> fetchMap(ids, entityModel, ignoreMissing);
            return lazy ? createProxy(loader, idList, entityModel.getType()) : loader.get();

        } else {
            Object id = value instanceof Document ? decodeDocument((Document) value) : value;
            // If processId already decoded the value into an entity instance, return it directly
            if (entityModel.getType().isInstance(id)) {
                return id;
            }
            List<Object> ids = List.of(stripDbRef(id));
            Supplier<Object> loader = () -> {
                Object cached = lookupInSession(id, entityModel);
                return cached != null ? cached : fetchSingle(id, entityModel, ignoreMissing);
            };
            return lazy ? createProxy(loader, ids, entityModel.getType()) : loader.get();
        }
    }

    private Object fetchSingle(Object id, EntityModel entityModel, boolean ignoreMissing) {
        var query = id instanceof DBRef
                ? datastore.find(mapper.getClassFromCollection(((DBRef) id).getCollectionName()))
                : datastore.find(entityModel.getType());
        try (var cursor = query.filter(eq("_id", stripDbRef(id))).iterator()) {
            Object result = cursor.tryNext();
            if (result == null && !ignoreMissing) {
                throw new ReferenceException(Sofia.missingReferencedEntity(entityModel.getType().getSimpleName()));
            }
            return result;
        }
    }

    private List<Object> fetchCollectionMerged(List<?> rawIds, EntityModel entityModel, boolean ignoreMissing) {
        Map<RefKey, Object> idMap = resolveIds(rawIds, entityModel, ignoreMissing);
        return mapIdsToValues(rawIds, idMap, entityModel).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * Resolves every id in rawIds, nested lists included, from the session first and then with one query per collection.
     * Multi-dimensional references nest their ids, so callers rebuild the shape with {@link #mapIdsToValues}.
     */
    private Map<RefKey, Object> resolveIds(List<?> rawIds, EntityModel entityModel, boolean ignoreMissing) {
        List<Object> flatIds = extractFlatIds(new ArrayList<>(rawIds));
        Map<RefKey, Object> idMap = new HashMap<>(partialSessionLookup(flatIds, entityModel));

        List<Object> missingIds = flatIds.stream()
                .filter(id -> !idMap.containsKey(RefKey.of(id, entityModel)))
                .collect(Collectors.toList());

        if (!missingIds.isEmpty()) {
            idMap.putAll(buildIdMap(missingIds, entityModel, ignoreMissing));
        }
        return idMap;
    }

    private Map<RefKey, Object> buildIdMap(List<?> ids, EntityModel entityModel, boolean ignoreMissing) {
        Map<String, List<Object>> byCollection = new HashMap<>();
        for (Object id : ids) {
            if (id instanceof DBRef) {
                byCollection.computeIfAbsent(((DBRef) id).getCollectionName(), k -> new ArrayList<>()).add(((DBRef) id).getId());
            } else {
                byCollection.computeIfAbsent(entityModel.collectionName(), k -> new ArrayList<>()).add(id);
            }
        }

        Map<RefKey, Object> idMap = new HashMap<>();
        for (Entry<String, List<Object>> entry : byCollection.entrySet()) {
            idMap.putAll(queryCollection(entry.getKey(), extractFlatIds(entry.getValue()), entityModel, ignoreMissing));
        }
        return idMap;
    }

    private Map<RefKey, Object> queryCollection(String collection, List<Object> collectionIds, EntityModel entityModel,
            boolean ignoreMissing) {
        Map<RefKey, Object> idMap = new HashMap<>();
        try (MongoCursor<?> cursor = datastore.find(mapper.getClassFromCollection(collection)).disableValidation()
                .filter(in("_id", collectionIds)).iterator()) {
            while (cursor.hasNext()) {
                Object entity = cursor.next();
                idMap.put(new RefKey(collection, storedId(mapper.getId(entity))), entity);
            }
            if (!ignoreMissing && idMap.size() != collectionIds.stream().map(DecodeSession::idKey).distinct().count()) {
                throw new ReferenceException(Sofia.missingReferencedEntities(entityModel.getType().getSimpleName()));
            }
        }
        return idMap;
    }

    /**
     * Converts a mapped id to what a stored reference to it is read as, which can be another type: an enum's name, say.
     */
    // shortcut: encoding runs the persist callbacks of an entity nested in an id, keep the _id as decoded if one needs that
    @Nullable
    private Object storedId(@Nullable Object id) {
        if (id == null || keyedAsMapped(id.getClass())) {
            return id;
        }
        CodecRegistry registry = datastore.getCodecRegistry();
        BsonDocument stored = new BsonDocument();
        BsonDocumentWriter writer = new BsonDocumentWriter(stored);
        document(writer, () -> {
            writer.writeName("_id");
            ((Codec<Object>) registry.get(id.getClass())).encode(writer, id, EncoderContext.builder().build());
        });
        DecoderContext context = DecoderContext.builder().build();
        Object read = registry.get(Document.class).decode(new BsonDocumentReader(stored), context).get("_id");
        // a compound id is decoded further, as a DBRef's is
        return read instanceof Document ? decodeDocument((Document) read) : read;
    }

    /**
     * @return true if an id of this type is an entity to use as it is: one read back as that entity rather than as a
     *         {@code Document}, or one whose persist callbacks encoding it would run during a load
     */
    private boolean keyedAsMapped(Class<?> idType) {
        if (!mapper.isMappable(idType)) {
            return false;
        }
        EntityModel model = mapper.getEntityModel(idType);
        LifecycleCallbacks callbacks = model.lifecycle(mapper.getGlobalListeners());
        return model.useDiscriminator() && model.discriminatorKey().equals(mapper.getConfig().discriminatorKey())
                || callbacks.handles(PrePersist.class) || callbacks.handles(PostPersist.class);
    }

    private List<Object> mapIdsToValues(List<?> ids, Map<RefKey, Object> idMap, EntityModel entityModel) {
        List<Object> values = new ArrayList<>(Arrays.asList(new Object[ids.size()]));
        for (int i = 0; i < ids.size(); i++) {
            Object id = ids.get(i);
            Object resolved = id instanceof List
                    ? mapIdsToValues((List<?>) id, idMap, entityModel)
                    : idMap.get(RefKey.of(id, entityModel));
            if (resolved != null) {
                values.set(i, resolved);
            }
        }
        return values;
    }

    private Map<Object, Object> fetchMap(Map<Object, Object> ids, EntityModel entityModel, boolean ignoreMissing) {
        // one query per collection, and an entry whose document is gone is left out rather than
        // ending the load; buildIdMap() throws a ReferenceException unless ignoreMissing is set
        Map<RefKey, Object> idMap = resolveIds(new ArrayList<>(ids.values()), entityModel, ignoreMissing);
        Map<Object, Object> values = new LinkedHashMap<>();
        for (Entry<Object, Object> entry : ids.entrySet()) {
            // a Map<K, List<E>> holds a list of ids per key; resolve it the way a list reference is resolved
            Object resolved = entry.getValue() instanceof List<?> list
                    ? mapIdsToValues(list, idMap, entityModel).stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList())
                    : idMap.get(RefKey.of(entry.getValue(), entityModel));
            if (resolved != null) {
                values.put(entry.getKey(), resolved);
            }
        }
        return values;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> extractFlatIds(List<Object> ids) {
        List<Object> flat = new ArrayList<>();
        for (Object id : ids) {
            if (id instanceof List) {
                flat.addAll(extractFlatIds((List<Object>) id));
            } else {
                flat.add(id);
            }
        }
        return flat;
    }

    private List<?> decodeEmbeddedEntities(List<?> value) {
        Codec<?> codec = getDatastore().getCodecRegistry().get(getEntityModelForField().getType());
        return value.stream()
                .filter(v -> v instanceof Document && ((Document) v).containsKey("_id"))
                .map(d -> codec.decode(new DocumentReader((Document) d, mapper.getConversions()), DecoderContext.builder().build()))
                .collect(Collectors.toList());
    }

    private Object decodeDocument(Document value) {
        return ObjectCodec.forIds(getDatastore().getCodecRegistry())
                .decode(new DocumentReader(value, mapper.getConversions()), DecoderContext.builder().build());
    }

    private static Object stripDbRef(Object id) {
        return id instanceof DBRef ? ((DBRef) id).getId() : id;
    }

    private static List<Object> stripDbRefs(List<?> ids) {
        return ids.stream().map(ReferenceCodec::stripDbRef).collect(Collectors.toList());
    }

    private record ProxyFactory(MethodHandle constructor, MethodHandle handlerSetter) {
    }

    /**
     * Identifies a referenced document by collection as well as id: a list of DBRefs can point at documents in
     * different collections that share an id.
     */
    private record RefKey(String collection, Object id) {
        RefKey {
            id = DecodeSession.idKey(id);
        }

        static RefKey of(Object id, EntityModel entityModel) {
            return id instanceof DBRef dbRef
                    ? new RefKey(dbRef.getCollectionName(), dbRef.getId())
                    : new RefKey(entityModel.collectionName(), id);
        }
    }
}

package dev.morphia.mapping.codec;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mongodb.lang.Nullable;

import dev.morphia.MorphiaDatastore;
import dev.morphia.annotations.PostLoad;
import dev.morphia.annotations.PostPersist;
import dev.morphia.annotations.PreLoad;
import dev.morphia.annotations.PrePersist;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.pojo.CodecPlan;
import dev.morphia.mapping.codec.pojo.EntityDecoder;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.LifecycleDecoder;
import dev.morphia.mapping.codec.pojo.LifecycleEncoder;
import dev.morphia.mapping.codec.pojo.MorphiaCodec;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks;

import org.bson.codecs.Codec;
import org.bson.codecs.configuration.CodecProvider;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.codecs.pojo.PropertyCodecProvider;

/**
 * Provider for codecs for Morphia entities
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class MorphiaCodecProvider implements CodecProvider {
    // Looked up concurrently. Not computeIfAbsent: building a codec looks up other codecs, which may land back here.
    private final Map<Class<?>, Codec<?>> codecs = new ConcurrentHashMap<>();
    private final Mapper mapper;
    private final Conversions conversions;
    private final List<PropertyCodecProvider> propertyCodecProviders = new ArrayList<>();
    private MorphiaDatastore datastore;

    /**
     * Creates a provider
     *
     * @param datastore
     */
    public MorphiaCodecProvider(MorphiaDatastore datastore) {
        this.datastore = datastore;
        this.mapper = datastore.getMapper();
        this.conversions = mapper.getConversions();

        // the first provider to return a codec wins, so the ones registered through ServiceLoader go ahead of Morphia's
        // own: they can then take over Map and Collection types, which the defaults would otherwise claim
        // found once per mapper, but instantiated per datastore: a provider may keep state, or cache codecs from a registry
        mapper.getPropertyCodecProviders().forEach(provider -> propertyCodecProviders.add(provider.get()));

        propertyCodecProviders.addAll(List.of(new MorphiaMapPropertyCodecProvider(datastore, conversions),
                new MorphiaCollectionPropertyCodecProvider()));
    }

    /**
     * @return true if the entity's own callbacks or a configured global listener handle one of the events for it
     */
    @SafeVarargs
    private boolean runsLifecycle(EntityModel model, Class<? extends Annotation>... events) {
        LifecycleCallbacks callbacks = model.lifecycle(mapper.getGlobalListeners());
        for (Class<? extends Annotation> event : events) {
            if (callbacks.handles(event)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public <T> Codec<T> get(Class<T> type, CodecRegistry registry) {
        MorphiaCodec<T> codec = (MorphiaCodec<T>) codecs.get(type);
        EntityModel model = codec == null ? mapper.mapEntity(type) : null;
        if (model != null) {
            if (model.getType() != type) {
                // a proxy, anonymous subclass or @ExternalEntity stand-in shares the codec of the type it's mapped as
                return (Codec<T>) get(model.getType(), registry);
            }
            codec = new MorphiaCodec<>(datastore, model, propertyCodecProviders, mapper.getDiscriminatorLookup(), registry, conversions);
            if (runsLifecycle(model, PrePersist.class, PostPersist.class)) {
                codec.setEncoder(new LifecycleEncoder(codec));
            }
            // the lifecycle decoder creates the instance before decoding its properties, which a constructor-mapped
            // entity can't survive, so use it only when something handles a load event for this entity
            if (runsLifecycle(model, PreLoad.class, PostLoad.class)) {
                codec.setDecoder(new LifecycleDecoder(codec));
            }
            // another thread may have built one meanwhile; keep the first so every caller shares it
            MorphiaCodec<T> existing = (MorphiaCodec<T>) codecs.putIfAbsent(type, codec);
            if (existing != null) {
                codec = existing;
            }
        }

        return codec;
    }

    /**
     * Creates a codec that uses an existing entity for loading rather than creating a new instance.
     *
     * @param entity   the entity to refresh
     * @param registry the codec registry
     * @param <T>      the entity type
     * @return the new codec
     */
    @Nullable
    public <T> Codec<T> getRefreshCodec(T entity, CodecRegistry registry) {
        EntityModel model = mapper.getEntityModel(entity.getClass());
        // decode with the entity's regular plan, so the property codecs this datastore already resolved are reused. a
        // subclass may provide some other codec for the entity; then the refresh codec builds a plan of its own
        CodecPlan plan = get(model.getType(), registry) instanceof MorphiaCodec<?> regular && regular.getPlan().model() == model
                ? regular.getPlan()
                : null;
        return new MorphiaCodec<>(datastore, model, propertyCodecProviders, mapper.getDiscriminatorLookup(), registry, conversions,
                plan) {
            @Override
            protected EntityDecoder<T> getDecoder() {
                return new EntityDecoder<>(this) {
                    @Override
                    protected MorphiaInstanceCreator getInstanceCreator() {
                        return new MorphiaInstanceCreator() {
                            @Override
                            public T getInstance() {
                                return entity;
                            }

                            @Override
                            public void set(@Nullable Object value, PropertyModel model) {
                                model.getAccessor().set(entity, value);
                            }

                            @Override
                            public boolean isEagerInstanceSafe() {
                                return true;
                            }
                        };
                    }
                };
            }
        };
    }

    public Map<Class<?>, Codec<?>> codecs() {
        return codecs;
    }

    public MorphiaDatastore datastore() {
        return datastore;
    }

    public List<PropertyCodecProvider> propertyCodecProviders() {
        return propertyCodecProviders;
    }

    protected Mapper getMapper() {
        return mapper;
    }

    @Override
    public String toString() {
        return String.format("MorphiaCodecProvider{propertyCodecProviders=%s}", propertyCodecProviders);
    }
}

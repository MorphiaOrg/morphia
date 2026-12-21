package dev.morphia.mapping.codec;

import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.MappingException;

/**
 * A cache of {@code (collection, id) -> entity instance} used while decoding. It serves two purposes:
 *
 * <ol>
 * <li>cycle safety: an entity is published to the session <em>before</em> its properties are decoded, so a
 * reference cycle A&rarr;B&rarr;A resolves to the in-progress instance instead of recursing forever</li>
 * <li>deduplication: two {@code @Reference} fields pointing at the same document decode to the same
 * Java instance</li>
 * </ol>
 *
 * <p>
 * A session is <em>installed</em> on the current thread only for the duration of a decode, via
 * {@link #decoding(Supplier)}. It is never left behind on the thread: an owner that is never closed
 * (an unclosed cursor, say) can leak at most the session object itself, which is unreachable garbage,
 * rather than poisoning later decodes on that thread with stale entities.
 *
 * <p>
 * Entities being decoded live in an unbounded in-flight map that is emptied as each decode finishes.
 * Completed entities move to a bounded LRU cache so that a cursor over a very large result set does not
 * retain every document it has seen; eviction costs deduplication but never cycle safety. The bound
 * comes from {@link dev.morphia.config.MorphiaConfig#decodeSessionCacheSize()}, where {@code 0}
 * disables cross-document caching entirely while leaving cycle safety intact.
 *
 * @hidden
 * @morphia.internal
 */
@MorphiaInternal
public class DecodeSession {
    /**
     * The bound used when no configuration is at hand; also the default for
     * {@link MorphiaConfig#decodeSessionCacheSize()}.
     */
    public static final int DEFAULT_CACHE_SIZE = 1_000;

    private static final ThreadLocal<DecodeSession> CURRENT = new ThreadLocal<>();

    private static final Object CONSTRUCTING = new Object();

    private final int maxCached;

    private final boolean partial;

    private boolean cacheable = true;

    // the collection the decodes this session is installed for read from, or null if unknown
    @Nullable
    private String readsFrom;

    // the collection the current decode's top-level documents were read from, and how deeply nested in one it is
    @Nullable
    private String source;

    private int depth;

    @Nullable
    private Map<Key, Object> inFlight;

    @Nullable
    private Map<Key, Object> cache;

    /**
     * Creates a session bounded by {@link #DEFAULT_CACHE_SIZE}. Prefer {@link #forConfig(MorphiaConfig)}
     * wherever the configuration is reachable.
     */
    public DecodeSession() {
        this(DEFAULT_CACHE_SIZE);
    }

    /**
     * Creates a session that will cache at most {@code maxCached} completed entities.
     *
     * @param maxCached the cache bound; {@code 0} disables caching of completed entities
     */
    public DecodeSession(int maxCached) {
        this(maxCached, false);
    }

    private DecodeSession(int maxCached, boolean partial) {
        this.maxCached = Math.max(0, maxCached);
        this.partial = partial;
    }

    /**
     * Creates a session bounded by {@link MorphiaConfig#decodeSessionCacheSize()}.
     *
     * @param config the configuration to read the bound from
     * @return the new session
     */
    public static DecodeSession forConfig(MorphiaConfig config) {
        return new DecodeSession(config.decodeSessionCacheSize());
    }

    /**
     * Creates a session for a decode whose results are partial documents -- a projection or an aggregation's output,
     * say. The entities it decodes are never cached, since they must not later stand in for the stored entity, but
     * references fetched while decoding them are full queries and are cached as usual.
     *
     * @param config the configuration to read the bound from
     * @return the new session
     */
    public static DecodeSession forPartialResults(MorphiaConfig config) {
        return new DecodeSession(config.decodeSessionCacheSize(), true);
    }

    /**
     * Names the collection the documents this session decodes are read from. An entity read from there is keyed under it
     * rather than its model's collection, which can differ: a subtype's document stored in its supertype's collection,
     * say, is looked up by a reference to the supertype under that collection.
     *
     * @param collection the collection the decoded documents are read from, or null to key them under their models'
     * @return this
     */
    public DecodeSession readingFrom(@Nullable String collection) {
        readsFrom = collection;
        return this;
    }

    /**
     * @return the session installed on the current thread, or {@code null} if none
     */
    @Nullable
    public static DecodeSession current() {
        return CURRENT.get();
    }

    /**
     * Runs {@code action} with this session installed on the current thread, removing it again when the
     * action completes. If another session is already installed -- a reference being fetched part way
     * through an outer decode, for instance -- that one stays in place and this session is not used, so
     * the whole object graph shares a single cache. Whether the entities completed during {@code action} are cached
     * follows this session either way: not for a {@link #forPartialResults partial} decode, otherwise yes. The
     * previous setting is restored afterwards, so a full query nested in a partial decode (a reference fetch) caches its
     * entities and a partial query nested in a full one does not. In-flight entities are always shared, so cycle safety
     * is unaffected.
     *
     * @param action the decode to run
     * @param <T>    the decoded type
     * @return whatever {@code action} returns
     */
    public <T> T decoding(Supplier<T> action) {
        DecodeSession outer = CURRENT.get();
        DecodeSession installed = outer != null ? outer : this;
        boolean previous = installed.cacheable;
        String previousSource = installed.source;
        int previousDepth = installed.depth;
        installed.cacheable = !partial;
        installed.source = readsFrom;
        installed.depth = 0;
        if (outer == null) {
            CURRENT.set(this);
        }
        try {
            return action.get();
        } finally {
            installed.cacheable = previous;
            installed.source = previousSource;
            installed.depth = previousDepth;
            if (outer == null) {
                CURRENT.remove();
            }
        }
    }

    /**
     * Starts decoding an entity, which {@link #exit} must follow. A top-level document is keyed under the collection it
     * was read from, when that is known; anything nested in it was not read from there, so it keeps its model's.
     *
     * @param mapped the collection the entity's model maps to
     * @return the collection to key the entity under
     */
    public String enter(String mapped) {
        return depth++ == 0 && source != null ? source : mapped;
    }

    /**
     * Finishes decoding an entity started with {@link #enter}.
     */
    public void exit() {
        depth--;
    }

    /**
     * Publishes an entity whose properties have not been decoded yet. It is visible to {@link #lookup} so
     * that cycles terminate, and is never evicted; {@link #complete} or {@link #discard} must follow.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     * @param entity     the entity instance being decoded
     */
    public void registerInFlight(String collection, Object id, Object entity) {
        if (inFlight == null) {
            inFlight = new LinkedHashMap<>();
        }
        inFlight.put(new Key(collection, id), entity);
    }

    /**
     * Records that an entity is being decoded but has no instance to publish yet, because its creator needs the
     * decoded values to build one. A reference back to it before {@link #complete} or {@link #discard} is a cycle
     * that cannot be resolved, so {@link #lookup} fails fast rather than letting the decode recurse until the stack
     * overflows.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     */
    public void registerConstructing(String collection, Object id) {
        registerInFlight(collection, id, CONSTRUCTING);
    }

    /**
     * Marks an in-flight entity as fully decoded, moving it to the bounded cache.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     */
    public void complete(String collection, Object id) {
        if (inFlight != null) {
            Object entity = inFlight.remove(new Key(collection, id));
            if (entity != null && entity != CONSTRUCTING) {
                register(collection, id, entity);
            }
        }
    }

    /**
     * Drops an in-flight entity without caching it, for a decode that failed part way through.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     */
    public void discard(String collection, Object id) {
        if (inFlight != null) {
            inFlight.remove(new Key(collection, id));
        }
    }

    /**
     * Caches a fully decoded entity.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     * @param entity     the decoded entity instance
     */
    public void register(String collection, Object id, Object entity) {
        if (maxCached == 0 || !cacheable) {
            return;
        }
        if (cache == null) {
            cache = new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Key, Object> eldest) {
                    return size() > maxCached;
                }
            };
        }
        cache.put(new Key(collection, id), entity);
    }

    /**
     * Returns a known entity, preferring one that is still being decoded so that cycles resolve.
     *
     * @param collection the MongoDB collection name
     * @param id         the entity's {@code _id} value
     * @return the entity, or {@code null} if this session has not seen it
     * @throws MappingException if the entity is still being built by a creator that cannot publish it early, which
     *                          means it is being referenced from within its own decode
     */
    @Nullable
    public Object lookup(String collection, Object id) {
        Key key = new Key(collection, id);
        Object entity = inFlight != null ? inFlight.get(key) : null;
        if (entity == CONSTRUCTING) {
            throw new MappingException(("Cyclic reference to %s/%s can not be resolved: the entity is created through a "
                    + "constructor taking its properties, so it has no instance until its decode completes. Make one of "
                    + "the references in the cycle lazy.").formatted(collection, id));
        }
        return entity != null ? entity : (cache != null ? cache.get(key) : null);
    }

    /**
     * Converts an id into a form whose equality matches MongoDB's. Embedded documents compare by field order in MongoDB,
     * so {@code {a: 1, b: 2}} and {@code {b: 2, a: 1}} are distinct ids, but Java's {@link Map#equals} ignores order.
     * Documents (at any depth) are therefore turned into ordered lists of their entries.
     *
     * @param id the id value
     * @return a value usable as a map key for that id
     */
    @Nullable
    public static Object idKey(@Nullable Object id) {
        if (id instanceof Map<?, ?> map) {
            List<Object> entries = new ArrayList<>(map.size());
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                entries.add(new SimpleImmutableEntry<>(entry.getKey(), idKey(entry.getValue())));
            }
            return new OrderedDocument(entries);
        } else if (id instanceof List<?> list) {
            List<Object> elements = new ArrayList<>(list.size());
            for (Object element : list) {
                elements.add(idKey(element));
            }
            return elements;
        }
        return id;
    }

    private record OrderedDocument(List<Object> entries) {
    }

    private static final class Key {
        private final String collection;
        private final Object id;

        Key(String collection, Object id) {
            this.collection = collection;
            this.id = idKey(id);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Key)) {
                return false;
            }
            Key other = (Key) o;
            return collection.equals(other.collection) && Objects.equals(id, other.id);
        }

        @Override
        public int hashCode() {
            return 31 * collection.hashCode() + Objects.hashCode(id);
        }
    }
}

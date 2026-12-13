package dev.morphia.mapping.codec.pojo;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.Mapper;
import dev.morphia.mapping.codec.DecodeSession;
import dev.morphia.mapping.codec.MorphiaInstanceCreator;

/**
 * The steps every entity decoder takes to register an entity with the active {@link DecodeSession}, shared by
 * {@link EntityDecoder} and {@link LifecycleDecoder}: publish it under its stored id before its properties are decoded,
 * complete or discard that entry exactly once, and register it late when it couldn't be keyed up front.
 * <p>
 * Stateless on purpose: each decoder keeps the entity's key and flags in its own locals, so registering allocates
 * nothing and doesn't depend on the JIT inlining these calls to remove a per-entity object.
 */
@MorphiaInternal
final class DecodeRegistration {
    private DecodeRegistration() {
    }

    /**
     * Registers an entity under the id it's stored with, before any of its properties are decoded: in flight if its
     * creator can hand out the instance now, so a reference cycle back to it terminates, or as under construction, so
     * one fails fast instead of recursing.
     *
     * @param key the id as stored, or null if it couldn't be read, which registers nothing
     * @return true if the instance was published in flight
     */
    static boolean register(DecodeSession session, EntityModel model, MorphiaInstanceCreator creator, @Nullable Object key) {
        if (key == null) {
            return false;
        }
        if (creator.isEagerInstanceSafe()) {
            session.registerInFlight(model.collectionName(), key, creator.getInstance());
            return true;
        }
        session.registerConstructing(model.collectionName(), key);
        return false;
    }

    /**
     * Completes a keyed entity's entry once it has decoded successfully, callbacks included, or discards it. Called
     * exactly once, from the decode's {@code finally}.
     *
     * @param key the key the entity was registered under, or null if it wasn't, which does nothing
     */
    static void finish(@Nullable DecodeSession session, EntityModel model, @Nullable Object key, boolean succeeded) {
        if (session != null && key != null) {
            if (succeeded) {
                session.complete(model.collectionName(), key);
            } else {
                session.discard(model.collectionName(), key);
            }
        }
    }

    /**
     * Registers a decoded entity that wasn't registered in flight: under the id it's stored with when it was read, which
     * is what references look entities up by, otherwise under its mapped id, so later references to it reuse it.
     *
     * @param stored the id as stored, or null to use the mapped id
     */
    static void registerLate(DecodeSession session, EntityModel model, Mapper mapper, @Nullable Object stored,
            Object instance) {
        // the mapped value can differ from the stored one for converted id types
        Object key = stored != null ? stored : mapper.getId(instance);
        if (key != null) {
            session.register(model.collectionName(), key, instance);
        }
    }
}

package dev.morphia.mapping;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

import com.mongodb.lang.Nullable;

import dev.morphia.EntityListener;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.ExternalEntity;
import dev.morphia.annotations.PostLoad;
import dev.morphia.annotations.PostPersist;
import dev.morphia.annotations.PreLoad;
import dev.morphia.annotations.PrePersist;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.Conversions;
import dev.morphia.mapping.codec.MorphiaPropertyCodecProvider;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.conventions.MorphiaConvention;

/**
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public interface Mapper {

    /**
     * Special name that can never be used. Used as default for some fields to indicate default state.
     *
     * @morphia.internal
     */
    @MorphiaInternal
    String IGNORED_FIELDNAME = ".";

    @MorphiaInternal
    List<Class<? extends Annotation>> MAPPING_ANNOTATIONS = List.of(Entity.class, ExternalEntity.class);

    @MorphiaInternal
    List<Class<? extends Annotation>> LIFECYCLE_ANNOTATIONS = List.of(PrePersist.class,
            PreLoad.class,
            PostPersist.class,
            PostLoad.class);

    /**
     * @return the copied Mapper
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    Mapper copy();

    /**
     * @param discriminator the lookup value
     * @return the class mapped to this discriminator value
     */
    Class getClass(String discriminator);

    /**
     * Looks up the class mapped to a named collection.
     *
     * @param collection the collection name
     * @param <T>        the class type
     * @return the Class mapped to this collection name
     * @morphia.internal
     */
    @MorphiaInternal
    <T> Class<T> getClassFromCollection(String collection);

    /**
     * Whether more than one mapped class stores its documents in a collection, so that a query on one of them needs the
     * discriminator to tell its documents apart. It reflects the classes mapped so far.
     *
     * @param collection the collection name
     * @return true if two or more mapped classes use the collection
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    boolean isSharedCollection(String collection);

    /**
     * @return the DiscriminatorLookup in use
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    DiscriminatorLookup getDiscriminatorLookup();

    /**
     * @return the Conversions instance used by this Mapper
     * @morphia.internal
     * @hidden
     */
    @MorphiaInternal
    Conversions getConversions();

    /**
     * Gets the {@link EntityModel} for a type, mapping the type first if it isn't mapped yet.
     *
     * @param type the type to process
     * @return the EntityModel for the type
     * @throws NotMappableException if the type can't be mapped
     * @see #mapEntity(Class)
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    EntityModel getEntityModel(Class type);

    /**
     * Gets the {@link EntityModel} for a type, mapping the type first if it isn't mapped yet. A proxy or an anonymous
     * subclass gets the model of the class it's mapped as, and an {@code @ExternalEntity} stand-in that of its target.
     *
     * @param type the class to map
     * @return the EntityModel, or null if the type can't be mapped
     * @see #getEntityModel(Class)
     */
    @Nullable
    EntityModel mapEntity(@Nullable Class type);

    /**
     * Gets the ID value for an entity
     *
     * @param entity the entity to process
     * @return the ID value
     */
    @Nullable
    Object getId(@Nullable Object entity);

    /**
     * @return the global listeners listed in {@link MorphiaConfig#listeners()}. They run for every entity they accept.
     *         {@code @EntityListeners} declares the listeners of one entity.
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    List<EntityListener<?>> getGlobalListeners();

    /**
     * @return the {@link MorphiaConvention}s registered through {@link java.util.ServiceLoader}, which every entity
     *         model this mapper builds applies after Morphia's own conventions
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    default List<MorphiaConvention> getConventions() {
        List<MorphiaConvention> conventions = new ArrayList<>();
        ServiceLoader.load(MorphiaConvention.class).forEach(conventions::add);
        return conventions;
    }

    /**
     * @return the {@link MorphiaPropertyCodecProvider}s registered through {@link ServiceLoader}. Each call to
     *         {@link ServiceLoader.Provider#get()} makes a new instance, so every datastore gets its own
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    default List<ServiceLoader.Provider<MorphiaPropertyCodecProvider>> getPropertyCodecProviders() {
        return ServiceLoader.load(MorphiaPropertyCodecProvider.class).stream().toList();
    }

    /**
     * @return collection of EntityModels
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    List<EntityModel> getMappedEntities();

    /**
     * @return the options used by this Mapper
     */
    MorphiaConfig getConfig();

    /**
     * Checks if a type is mappable or not
     *
     * @param type the class to check
     * @param <T>  the type
     * @return true if the type is mappable
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    <T> boolean isMappable(@Nullable Class<T> type);

    /**
     * Checks to see if a Class has been mapped.
     *
     * @param c the Class to check
     * @return true if the Class has been mapped
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    boolean isMapped(Class c);

    /**
     * Maps a set of classes
     *
     * @param entityClasses the classes to map
     * @return the EntityModel references
     * @hidden
     */
    List<EntityModel> map(Class... entityClasses);

    /**
     * Maps a set of classes
     *
     * @hidden
     * @param classes the classes to map
     * @return the list of mapped classes
     */
    List<EntityModel> map(List<Class<?>> classes);

    /**
     * Tries to map all classes in the package specified. Packages are normally listed in {@link MorphiaConfig#packages()}
     * instead, so mapping one that isn't logs a warning, once.
     *
     * @hidden
     * @param packageName the name of the package to process
     */
    void mapPackage(String packageName);

    /**
     * @param entityModel the model to register
     * @return the model
     * @hidden
     * @morphia.internal
     * @since 2.3
     */
    @MorphiaInternal
    EntityModel register(EntityModel entityModel);
}

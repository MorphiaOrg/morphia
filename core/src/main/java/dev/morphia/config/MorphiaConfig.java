package dev.morphia.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.morphia.EntityListener;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.PossibleValues;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Validation;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.converters.CodecProviderListConverter;
import dev.morphia.config.converters.DiscriminatorFunctionConverter;
import dev.morphia.config.converters.EntityListenerConverter;
import dev.morphia.config.converters.NamingStrategyConverter;
import dev.morphia.config.converters.PropertyAnnotationProviderConverter;
import dev.morphia.config.converters.QueryFactoryConverter;
import dev.morphia.internal.MorphiaInternals;
import dev.morphia.mapping.DateStorage;
import dev.morphia.mapping.DiscriminatorFunction;
import dev.morphia.mapping.MapperType;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.NamingStrategy;
import dev.morphia.mapping.PropertyDiscovery;
import dev.morphia.query.QueryFactory;
import dev.morphia.sofia.Sofia;

import org.bson.codecs.configuration.CodecProvider;
import org.eclipse.microprofile.config.spi.ConfigSource;
import org.eclipse.microprofile.config.spi.Converter;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.WithConverter;
import io.smallrye.config.WithDefault;

import static dev.morphia.config.MorphiaConfigHelper.dumpConfigurationFile;
import static dev.morphia.mapping.DiscriminatorFunction.className;
import static dev.morphia.mapping.NamingStrategy.identity;
import static io.smallrye.config.PropertiesConfigSourceLoader.*;

/**
 * Morphia's configuration. As of 3.0, the format and naming of the existing configuration values are stable.
 *
 * @since 2.4
 */
@ConfigMapping(prefix = "morphia")
public interface MorphiaConfig {

    /**
     * Tries to load a configuration from the default location.
     *
     * @return the loaded config
     */
    static MorphiaConfig load() {
        return load(MorphiaConfigHelper.MORPHIA_CONFIG_PROPERTIES);
    }

    /**
     * Tries to load a configuration from the default location using the given classloader.
     *
     * @param classLoader the classloader to use when loading resources from the classpath
     * @return the loaded config
     * @since 3.0
     */
    static MorphiaConfig load(ClassLoader classLoader) {
        return load(MorphiaConfigHelper.MORPHIA_CONFIG_PROPERTIES, classLoader);
    }

    /**
     * Parses and loads the configuration found at the given location
     *
     * @param location the location of the configuration to load. This can be a file path, a classpath resource, a URL, etc.
     *
     * @return the loaded configuration
     * @since 3.0
     */
    static MorphiaConfig load(String location) {
        return load(location, MorphiaInternals.contextClassLoader());
    }

    /**
     * Parses and loads the configuration found at the given location using the given classloader.
     *
     * @param location    the location of the configuration to load. This can be a file path, a classpath resource, a URL, etc.
     * @param classLoader the classloader to use when loading resources from the classpath
     *
     * @return the loaded configuration
     * @since 3.0
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    static MorphiaConfig load(String location, ClassLoader classLoader) {
        // smallrye reads a null loader as the thread's, so keep that lookup and fall back to Morphia's only if the thread has none
        ClassLoader loader = classLoader != null ? classLoader : MorphiaInternals.contextClassLoader();
        List<ConfigSource> configSources = inClassPath(location, 0, loader);
        rejectRenamedKeys(configSources);
        if (configSources.isEmpty()) {
            Sofia.logMissingConfigFile(location);
            return new ManualMorphiaConfig();
        }
        return new SmallRyeConfigBuilder()
                // smallrye uses the thread's loader too, and fails if there is none
                .forClassLoader(MorphiaInternals.contextClassLoader())
                .addDefaultInterceptors()
                // registered by type rather than with @WithConverter, which smallrye applies to the whole unsplit list
                .withConverter(EntityListener.class, 100, (Converter) new EntityListenerConverter(loader))
                .withMapping(MorphiaConfig.class)
                .withSources(configSources)
                .addDefaultSources()
                .build()
                .getConfigMapping(MorphiaConfig.class);
    }

    /**
     * Fails on a key that 3.0 renamed. Checked before the mapping is built: smallrye rejects an unknown key from the config file
     * with a message that doesn't name the replacement, and ignores one set as a system property or environment variable.
     */
    private static void rejectRenamedKeys(List<ConfigSource> configSources) {
        SmallRyeConfig raw = new SmallRyeConfigBuilder()
                .forClassLoader(MorphiaInternals.contextClassLoader())
                .addDefaultInterceptors()
                .withSources(configSources)
                .addDefaultSources()
                .build();
        if (raw.getConfigValue("morphia.codec-provider").getValue() != null) {
            throw new MappingException(Sofia.renamedConfigKey("morphia.codec-provider", "morphia.codec-providers"));
        }
    }

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig collectionNaming(NamingStrategy value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.collectionNaming = value;
        return newConfig;
    }

    /**
     * The database name that Morphia should use. This entry is required to be present and is the only necessary configuration element
     * you need to provide as all the other entries have discernible default values.
     *
     * @return the database name to be used with this configuration
     */
    @WithDefault("morphia")
    String database();

    /**
     * If true, collection caps will be applied to the database at start up.
     *
     * @return true if the caps should be applied
     */
    @WithDefault("false")
    Boolean applyCaps();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig applyCaps(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.applyCaps = value;
        return newConfig;
    }

    /**
     * If true, document validations will be enabled for entities/collections with validation mappings.
     *
     * @mongodb.driver.manual core/document-validation/
     * @return true if the validations should be applied
     * @see Validation
     */
    @WithDefault("false")
    Boolean applyDocumentValidations();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig applyDocumentValidations(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.applyDocumentValidations = value;
        return newConfig;
    }

    /**
     * If true, mapped indexes will be applied to the database at start up.
     *
     * @return true if the indexes should be applied
     */
    @WithDefault("false")
    Boolean applyIndexes();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig applyIndexes(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.applyIndexes = value;
        return newConfig;
    }

    /**
     * A comma delimited list of {@code CodecProvider} classes, each with a public no-argument constructor, that supply user
     * defined codecs for Morphia to use. The providers are consulted in list order and ahead of Morphia's own providers, so a
     * provider listed earlier takes precedence over a later one and over Morphia's built-in codecs for the same type.
     *
     * @return the user configured CodecProviders
     * @see CodecProvider
     * @since 3.0
     */
    @WithConverter(CodecProviderListConverter.class)
    Optional<List<CodecProvider>> codecProviders();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the providers, in the order they should be consulted
     * @return a new instance with the updated configuration
     * @see #codecProviders()
     * @since 3.0
     */
    default MorphiaConfig codecProviders(List<? extends CodecProvider> value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.codecProviders = new ArrayList<>(value);
        return newConfig;
    }

    /**
     * Sets the naming strategy to be used when generating collection names for entities if name is not explicitly given in the {@code
     * Entity} annotation
     * <p>
     * Possible values include the documented values below as well as the fully qualified class name of a user supplied strategy.
     *
     * @return the strategy to use
     * @see Entity
     * @see NamingStrategy
     */
    @WithDefault("camelCase")
    @PossibleValues({ "camelCase", "identity", "kebabCase", "lowerCase", "snakeCase", "fqcn" })
    @WithConverter(NamingStrategyConverter.class)
    NamingStrategy collectionNaming();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig database(String value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.database = value;
        return newConfig;
    }

    /**
     * The date storage configuration Morphia should use for JSR 310 types.
     *
     * @return the date storage configuration value
     */
    @WithDefault("utc")
    DateStorage dateStorage();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig dateStorage(DateStorage value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.dateStorage = value;
        return newConfig;
    }

    /**
     * The function to use when calculating the discriminator value for an entity
     *
     * @return the function to use
     * @see DiscriminatorFunction
     */
    @WithDefault("simpleName")
    @WithConverter(DiscriminatorFunctionConverter.class)
    @PossibleValues({ "className", "lowerClassName", "lowerSimpleName", "simpleName", "fqcn" })
    DiscriminatorFunction discriminator();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig discriminator(DiscriminatorFunction value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.discriminator = value;
        return newConfig;
    }

    /**
     * The document field name to use when storing discriminator values
     *
     * @return the discriminator property name
     */
    @WithDefault("_t")
    String discriminatorKey();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig discriminatorKey(String value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.discriminatorKey = value;
        return newConfig;
    }

    /**
     * The maximum number of decoded entities one decode session will cache.
     *
     * <p>
     * While decoding a query result, Morphia caches the entities it has decoded so that two
     * {@code @Reference} fields pointing at the same document resolve to the same Java instance rather
     * than two copies. This bounds that cache, so iterating a very large result set does not retain every
     * document it has seen. Once the bound is reached the least recently used entries are dropped, which
     * costs deduplication but never correctness.
     *
     * <p>
     * Set this to {@code 0} to turn deduplication off. Entities being decoded are tracked separately and
     * are never evicted, so cycles between references resolve safely whatever this is set to.
     *
     * @return the maximum number of entities to cache per decode session
     * @since 3.0
     */
    @WithDefault("1000")
    Integer decodeSessionCacheSize();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig decodeSessionCacheSize(Integer value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.decodeSessionCacheSize = value;
        return newConfig;
    }

    /**
     * Enable polymorphic queries. By default, Morphia will only query for the given type. However, in cases where subtypes are stored
     * in the same location, enabling this feature will instruct Morphia to fetch any subtypes that satisfy the query elements.
     *
     * @return true if polymorphic queries are enabled
     */
    @WithDefault("false")
    Boolean enablePolymorphicQueries();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig enablePolymorphicQueries(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.enablePolymorphicQueries = value;
        return newConfig;
    }

    /**
     * Instructs Morphia to ignore final fields: they're neither saved nor loaded.
     *
     * @return true if Morphia should ignore final fields
     */
    @WithDefault("false")
    Boolean ignoreFinals();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig ignoreFinals(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.ignoreFinals = value;
        return newConfig;
    }

    /**
     * Creates a new configuration based on the current one but updated to reflect the legacy configuration. This configuration is not
     * changed.
     * 
     * @return the update configuration
     *
     * @since 3.0
     */
    default MorphiaConfig legacy() {
        ManualMorphiaConfig newConfig = new ManualMorphiaConfig(this);
        newConfig.dateStorage = DateStorage.SYSTEM_DEFAULT;
        newConfig.discriminatorKey = "className";
        newConfig.discriminator = className();
        newConfig.collectionNaming = identity();
        newConfig.propertyNaming = identity();

        return newConfig;

    }

    /**
     * The mapper implementation to use. Defaults to {@link MapperType#REFLECTION} (reflection-based).
     * Set to {@link MapperType#CRITTER} to use the bytecode-generated mapper (requires critter dependencies).
     *
     * @return the mapper type to use
     * @since 3.0
     */
    @WithDefault("reflection")
    MapperType mapper();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig mapper(MapperType value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.mapper = value;
        return newConfig;
    }

    /**
     * A comma delimited list of global entity listener classes, each with a public no-argument constructor. Each listener runs
     * for every entity it accepts. A listener implements one or more of the per-event interfaces: {@link dev.morphia.PrePersistListener},
     * {@link dev.morphia.PostPersistListener}, {@link dev.morphia.PreLoadListener} and {@link dev.morphia.PostLoadListener}, and
     * each is called only for entities of its type argument, so a {@code PrePersistListener<Auditable>} sees {@code Auditable}
     * entities alone. Only {@code PreLoadListener}, {@link dev.morphia.PostPersistDocumentListener} and
     * {@link dev.morphia.PostLoadDocumentListener} take the {@code Document}, so Morphia can encode and decode without building
     * one unless a listener needs it. A listener that implements none of them is rejected when the mapper is created.
     * <p>
     * The listeners are read once, when the mapper is created, and a copy of the mapper shares the same instances. This
     * replaces {@code Mapper.addInterceptor}, which was removed in 3.0.
     *
     * @return the global listeners
     * @since 3.0
     */
    Optional<List<EntityListener<?>>> listeners();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the global listeners
     * @return a new instance with the updated configuration
     * @see #listeners()
     * @since 3.0
     */
    default MorphiaConfig listeners(List<? extends EntityListener<?>> value) {
        var newConfig = new ManualMorphiaConfig(this);
        newConfig.listeners = new ArrayList<>(value);
        return newConfig;
    }

    /**
     * A comma delimited list of packages that Morphia should map. If subpackages of a specific package should also be mapped, simply add
     * a '*' to the end of the package name. e.g., 'com.foo.bar.*'
     *
     * @return the list of packages to scan for entities
     */
    @WithDefault(".*")
    List<String> packages();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig packages(List<String> value) {
        var newConfig = new ManualMorphiaConfig(this);
        newConfig.packages = value;

        return newConfig;
    }

    /**
     * Specifies the providers of any external annotations to use as markers for properties for Morphia to consider while mapping. This
     * method is marked as internal only to note that, as a relatively lower level hook in to Morphia functionality, the regular
     * guarantees about stability do not apply. This property and its underlying types and behaviors are subject to potential change
     * based on the evolving needs of Morphia internals. Users who need it are encouraged to use it with that caveat in mind.
     *
     * Morphia annotations will, of course, always be used regardless of any additional types specified.
     *
     * @return the list of providers
     * @since 3.0
     * @morphia.internal
     *
     * @see PropertyAnnotationProvider
     */
    @MorphiaInternal
    @WithConverter(PropertyAnnotationProviderConverter.class)
    @WithDefault("dev.morphia.config.MorphiaPropertyAnnotationProvider")
    List<PropertyAnnotationProvider<?>> propertyAnnotationProviders();

    /**
     * Updates this configuration to include the new annotation providers for property discovery. If the default morphia provider is not
     * included it will be added.
     *
     * @param list the new providers
     *
     * @return this
     * @since 3.0
     * @morphia.internal
     * @see #propertyAnnotationProviders()
     */
    @MorphiaInternal
    default MorphiaConfig propertyAnnotationProviders(List<PropertyAnnotationProvider<?>> list) {
        var newConfig = new ManualMorphiaConfig(this);
        // Store only user-provided extras; MorphiaPropertyAnnotationProvider is always prepended by the getter
        newConfig.propertyAnnotationProviders = list.stream()
                .filter(p -> !(p instanceof MorphiaPropertyAnnotationProvider))
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        return newConfig;
    }

    /**
     * Determines how properties are discovered. The traditional value is by scanning for fields which involves a bit more reflective
     * work. Alternately, scanning can check for get/set method pairs to determine which class properties should be mapped.
     *
     * @return the discovery method to use
     * @see PropertyDiscovery
     */
    @Deprecated
    @WithDefault("fields")
    @PossibleValues(value = { "fields", "methods" }, fqcn = false)
    PropertyDiscovery propertyDiscovery();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig propertyDiscovery(PropertyDiscovery value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.propertyDiscovery = value;
        return newConfig;
    }

    /**
     * Defines the strategy to use when generating property names to document field names for storage in the database when not explicitly
     * set using {@code Property}.
     * <p>
     * Possible values include the documented values below as well as the fully qualified class name of a user supplied strategy.
     *
     * @return the naming strategy for properties unless explicitly set via @Property
     * @see Property
     * @see NamingStrategy
     */
    @WithDefault("identity")
    @WithConverter(NamingStrategyConverter.class)
    @PossibleValues({ "camelCase", "identity", "kebabCase", "lowerCase", "snakeCase", "fqcn" })
    NamingStrategy propertyNaming();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig propertyNaming(NamingStrategy value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.propertyNaming = value;
        return newConfig;
    }

    /**
     * Specifies the query factory to use. Typically, there is no need to set this value.
     *
     * @return the query factory
     */
    @WithConverter(QueryFactoryConverter.class)
    @WithDefault("dev.morphia.query.DefaultQueryFactory")
    QueryFactory queryFactory();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig queryFactory(QueryFactory value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.queryFactory = value;
        return newConfig;
    }

    /**
     * Instructs Morphia on how to handle empty Collections and Maps.
     *
     * @return true if Morphia should store empty values for lists/maps/sets/arrays
     */
    @WithDefault("false")
    Boolean storeEmpties();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig storeEmpties(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.storeEmpties = value;
        return newConfig;
    }

    /**
     * Instructs Morphia on how to handle null property values.
     *
     * @return true if Morphia should store null values
     */
    @WithDefault("false")
    Boolean storeNulls();

    /**
     * Updates this configuration with a new value and returns a new instance. The original instance is unchanged.
     *
     * @param value the new value
     * @return a new instance with the updated configuration
     * @since 3.0
     */
    default MorphiaConfig storeNulls(Boolean value) {
        var newConfig = new ManualMorphiaConfig(this);

        newConfig.storeNulls = value;
        return newConfig;
    }

    /**
     * Converts this instance in to the format needed for a configuration file
     *
     * @param showComplete true if all the entries should be shown. If false, only those settings with non-default values will be listed
     * @return the config file contents
     */
    default String toConfigFormat(boolean showComplete) {
        return dumpConfigurationFile(this, showComplete);
    }

}

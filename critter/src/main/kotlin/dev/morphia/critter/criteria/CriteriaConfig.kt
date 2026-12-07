package dev.morphia.critter.criteria

import dev.morphia.config.ManualMorphiaConfig
import dev.morphia.config.MorphiaConfig
import dev.morphia.config.converters.NamingStrategyConverter
import dev.morphia.mapping.MappingException
import dev.morphia.mapping.NamingStrategy
import dev.morphia.mapping.PropertyDiscovery
import java.io.InputStream
import java.util.Properties

const val CONFIG_FILE = "META-INF/morphia-config.properties"

/**
 * What the build knows of the mapping configuration.
 *
 * @param config what the shared discovery rules need
 * @param naming the naming strategy as configured, for the processor's note
 * @param source where the settings came from, for the processor's note
 */
class CriteriaConfig(val config: MorphiaConfig, val naming: String, val source: String)

/**
 * Reads the naming strategy and discovery mode from the module's config file, with processor
 * options overriding each.
 *
 * @param resource opens a resource of the compilation, or returns null if there is none
 */
@Suppress("DEPRECATION")
fun loadCriteriaConfig(
    options: Map<String, String>,
    resource: (String) -> InputStream?,
): CriteriaConfig {
    val file = Properties()
    resource(CONFIG_FILE)?.use { file.load(it) }
    val fileNaming = file.getProperty("morphia.property-naming")
    val fileDiscovery = file.getProperty("morphia.property-discovery")
    val optionNaming = options[CriteriaProcessor.NAMING_OPTION]
    val optionDiscovery = options[CriteriaProcessor.DISCOVERY_OPTION]

    val naming = optionNaming ?: fileNaming ?: "identity"
    val discovery = optionDiscovery ?: fileDiscovery ?: "fields"
    val fromFile =
        (optionNaming == null && fileNaming != null) ||
            (optionDiscovery == null && fileDiscovery != null)
    val fromOptions = optionNaming != null || optionDiscovery != null
    val source =
        when {
            fromFile && fromOptions -> "$CONFIG_FILE and processor options"
            fromFile -> CONFIG_FILE
            fromOptions -> "processor options"
            else -> "defaults"
        }
    val mode =
        when (discovery.lowercase()) {
            "fields" -> PropertyDiscovery.FIELDS
            "methods" -> PropertyDiscovery.METHODS
            else ->
                throw CriteriaException(
                    "Property discovery is 'fields' or 'methods', not '$discovery'"
                )
        }
    // defaults only: MorphiaConfig.load() would go looking for a config file through the context
    // class loader
    val config =
        ManualMorphiaConfig.configure()
            .propertyNaming(namingStrategy(naming))
            .propertyDiscovery(mode)
    return CriteriaConfig(config, naming, source)
}

private fun namingStrategy(value: String): NamingStrategy {
    val thread = Thread.currentThread()
    val original = thread.contextClassLoader
    // the converter loads a custom class through the context class loader, which under javac isn't
    // the processor path's
    thread.contextClassLoader = CriteriaConfig::class.java.classLoader
    try {
        return NamingStrategyConverter().convert(value)
    } catch (e: MappingException) {
        throw CriteriaException("Naming strategy '$value' is not on the annotation processor path")
    } catch (e: ClassCastException) {
        throw CriteriaException("Naming strategy '$value' is not a NamingStrategy")
    } finally {
        thread.contextClassLoader = original
    }
}

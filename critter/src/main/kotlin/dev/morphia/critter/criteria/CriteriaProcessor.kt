package dev.morphia.critter.criteria

import dev.morphia.annotations.ExternalEntity
import dev.morphia.mapping.MappingException
import java.io.IOException
import java.io.InputStream
import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.FilerException
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.tools.Diagnostic
import javax.tools.StandardLocation

/**
 * Writes a criteria class for every type Morphia maps. Experimental.
 *
 * A type can be mapped through a superclass or interface without carrying a Morphia annotation
 * itself, so the processor asks to see every type, and never claims the annotations it is shown.
 */
@Suppress("DEPRECATION")
class CriteriaProcessor : AbstractProcessor() {
    /** Every type this compilation has shown the processor, by qualified name. */
    private val local = mutableSetOf<String>()
    /** The mapped types whose criteria class has been written. */
    private val written = mutableSetOf<String>()
    /**
     * Mapped types with a property whose type didn't resolve; another processor may yet generate
     * it.
     */
    private val pending = mutableSetOf<String>()
    /**
     * The `@ExternalEntity` stand-ins this compilation has shown the processor, by qualified name.
     */
    private val standIns = mutableSetOf<String>()
    private var config: CriteriaConfig? = null
    private var configFailed = false
    private var noted = false

    override fun getSupportedAnnotationTypes() = setOf("*")

    override fun getSupportedOptions() = setOf(NAMING_OPTION, DISCOVERY_OPTION)

    override fun getSupportedSourceVersion(): SourceVersion = SourceVersion.latestSupported()

    override fun process(
        annotations: MutableSet<out TypeElement>,
        roundEnv: RoundEnvironment,
    ): Boolean {
        if (roundEnv.processingOver()) {
            return false
        }
        val hierarchy = Hierarchy(processingEnv.typeUtils)
        val types = roundEnv.rootElements.flatMap(::withNested)
        types.forEach { local += it.qualifiedName.toString() }
        // this round's mapped types, and earlier ones that were waiting for a type to be generated
        val waiting = pending.mapNotNull { processingEnv.elementUtils.getTypeElement(it) }
        val mapped =
            (types + waiting)
                .filter { it.qualifiedName.toString() !in written && hierarchy.isMapped(it) }
                .distinctBy { it.qualifiedName.toString() }
        mapped
            .filter { hierarchy.declaring(it, ExternalEntity::class.java) != null }
            .forEach { standIns += it.qualifiedName.toString() }
        val config = if (mapped.isEmpty()) null else config()
        if (config == null) {
            return false
        }
        val reader =
            PropertyReader(
                processingEnv,
                config,
                hierarchy,
                { it.qualifiedName.toString() in local },
                standIns(config, hierarchy),
            ) { message, element ->
                processingEnv.messager.printMessage(Diagnostic.Kind.WARNING, message, element)
            }

        // read and render everything before writing anything: one bad type stops the whole round
        var failed = false
        val sources = mutableListOf<Triple<TypeElement, String, String>>()
        for (type in mapped) {
            try {
                val model = reader.read(type)
                sources += Triple(type, model.qualifiedName, CriteriaWriter.write(model))
                pending -= type.qualifiedName.toString()
            } catch (e: UnresolvedTypeException) {
                pending += type.qualifiedName.toString()
            } catch (e: CriteriaException) {
                failed = error(e.message, type)
            } catch (e: MappingException) {
                failed = error(e.message, type)
            }
        }
        sources
            .groupBy { it.second }
            .filterValues { it.size > 1 }
            .forEach { (name, clashing) ->
                val entities = clashing.map { it.first.qualifiedName.toString() }.sorted()
                failed =
                    error(
                        "$name would be generated for both ${entities.joinToString(" and ")}",
                        clashing.first().first,
                    )
            }
        // a class of the generated name among the module's own sources: the Filer would refuse it,
        // but only
        // after others had been written
        sources
            .filter { it.second in local }
            .forEach { (type, name, _) -> failed = exists(name, type) }
        if (failed) {
            return false
        }
        for ((type, name, source) in sources) {
            try {
                processingEnv.filer.createSourceFile(name, type).openWriter().use {
                    it.write(source)
                }
                written += type.qualifiedName.toString()
                note(config)
            } catch (e: FilerException) {
                exists(name, type)
            }
        }
        return false
    }

    /** This compilation's stand-ins, by the qualified name of the type each describes. */
    private fun standIns(
        config: CriteriaConfig,
        hierarchy: Hierarchy,
    ): Map<String, List<TypeElement>> {
        // a reader only to read each annotation's target; it reads no properties
        val reader =
            PropertyReader(processingEnv, config, hierarchy, { false }, emptyMap()) { _, _ -> }
        return standIns
            .mapNotNull { processingEnv.elementUtils.getTypeElement(it) }
            .mapNotNull { standIn ->
                try {
                    reader.standInTarget(standIn)?.let { it.qualifiedName.toString() to standIn }
                } catch (e: UnresolvedTypeException) {
                    null // its target isn't generated yet; the stand-in itself waits for the next
                    // round
                }
            }
            .groupBy({ it.first }, { it.second })
    }

    private fun withNested(element: Element): List<TypeElement> =
        if (element is TypeElement) listOf(element) + element.enclosedElements.flatMap(::withNested)
        else emptyList()

    private fun config(): CriteriaConfig? {
        if (config == null && !configFailed) {
            try {
                config = loadCriteriaConfig(processingEnv.options, ::resource)
            } catch (e: CriteriaException) {
                configFailed = true
                error(e.message, null)
            }
        }
        return config
    }

    /** The module's own resource, or else one on the compilation's classpath. */
    private fun resource(path: String): InputStream? {
        for (location in listOf(StandardLocation.CLASS_OUTPUT, StandardLocation.CLASS_PATH)) {
            try {
                return processingEnv.filer.getResource(location, "", path).openInputStream()
            } catch (e: IOException) {
                // not there
            } catch (e: IllegalArgumentException) {
                // a location this compiler doesn't support
            }
        }
        return null
    }

    private fun note(config: CriteriaConfig) {
        if (!noted) {
            noted = true
            val discovery = config.config.propertyDiscovery().name.lowercase()
            processingEnv.messager.printMessage(
                Diagnostic.Kind.NOTE,
                "Morphia criteria generation is experimental " +
                    "(naming: ${config.naming}, discovery: $discovery, from ${config.source})",
            )
        }
    }

    private fun exists(name: String, type: TypeElement): Boolean =
        error("$name already exists; criteria for ${type.qualifiedName} cannot be generated", type)

    private fun error(message: String?, element: Element?): Boolean {
        processingEnv.messager.printMessage(
            Diagnostic.Kind.ERROR,
            message ?: "Criteria generation failed",
            element,
        )
        return true
    }

    companion object {
        const val NAMING_OPTION = "morphia.propertyNaming"
        const val DISCOVERY_OPTION = "morphia.propertyDiscovery"
    }
}

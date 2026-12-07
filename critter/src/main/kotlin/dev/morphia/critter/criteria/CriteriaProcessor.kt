package dev.morphia.critter.criteria

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement

/**
 * Writes a criteria class for every type Morphia maps. Experimental.
 *
 * A type can be mapped through a superclass or interface without carrying a Morphia annotation
 * itself, so the processor asks to see every type, and never claims the annotations it is shown.
 */
class CriteriaProcessor : AbstractProcessor() {
    override fun getSupportedAnnotationTypes() = setOf("*")

    override fun getSupportedOptions() = setOf(NAMING_OPTION, DISCOVERY_OPTION)

    override fun getSupportedSourceVersion(): SourceVersion = SourceVersion.latestSupported()

    override fun process(
        annotations: MutableSet<out TypeElement>,
        roundEnv: RoundEnvironment,
    ): Boolean {
        return false
    }

    companion object {
        const val NAMING_OPTION = "morphia.propertyNaming"
        const val DISCOVERY_OPTION = "morphia.propertyDiscovery"
    }
}

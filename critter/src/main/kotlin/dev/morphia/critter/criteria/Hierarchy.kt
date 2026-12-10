package dev.morphia.critter.criteria

import dev.morphia.annotations.Entity
import dev.morphia.annotations.ExternalEntity
import java.lang.annotation.Inherited
import javax.lang.model.element.ElementKind
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.util.Types

/**
 * A type's superclasses and type-level annotations, found the way the mappers' `ClassHierarchy`
 * finds them.
 */
class Hierarchy(private val types: Types) {
    /** The type's superclasses, nearest first, stopping before `Object` or an enum. */
    fun superclasses(type: TypeElement): List<TypeElement> =
        generateSequence(superclass(type), ::superclass).toList()

    /**
     * The first type that declares the annotation among the type, its superclasses and their
     * interfaces, in the order `ClassHierarchy.annotations` documents. Callers read the annotation
     * from it, as an instance or, for members that hold classes, as a mirror.
     */
    fun declaring(type: TypeElement, annotation: Class<out Annotation>): TypeElement? {
        val superclasses = superclasses(type)
        val visited = mutableSetOf<String>()
        val order = sequence {
            yield(type)
            if (annotation.isAnnotationPresent(Inherited::class.java)) {
                yieldAll(superclasses)
            }
            yieldAll(interfaces(type, visited))
            yieldAll(superclasses)
            superclasses.forEach { yieldAll(interfaces(it, visited)) }
        }
        return order.firstOrNull { candidate ->
            candidate.annotationMirrors.any {
                (it.annotationType.asElement() as TypeElement)
                    .qualifiedName
                    .contentEquals(annotation.name)
            }
        }
    }

    /**
     * True if Morphia maps the type and it is of a kind that gets a criteria class: not an enum or
     * an annotation.
     */
    fun isMapped(type: TypeElement): Boolean =
        (type.kind == ElementKind.CLASS ||
            type.kind == ElementKind.INTERFACE ||
            type.kind == ElementKind.RECORD) &&
            (declaring(type, Entity::class.java) != null ||
                declaring(type, ExternalEntity::class.java) != null)

    private fun superclass(type: TypeElement): TypeElement? {
        if (type.superclass.kind == TypeKind.NONE) {
            return null
        }
        val superclass = types.asElement(type.superclass) as? TypeElement ?: return null
        val stop =
            superclass.kind == ElementKind.ENUM ||
                superclass.qualifiedName.contentEquals("java.lang.Object")
        return if (stop) null else superclass
    }

    private fun interfaces(type: TypeElement, visited: MutableSet<String>): Sequence<TypeElement> =
        sequence {
            for (mirror in type.interfaces) {
                val element = types.asElement(mirror) as? TypeElement ?: continue
                if (visited.add(element.qualifiedName.toString())) {
                    yield(element)
                    yieldAll(interfaces(element, visited))
                }
            }
        }
}

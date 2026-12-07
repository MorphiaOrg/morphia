package dev.morphia.critter.criteria

import dev.morphia.annotations.Id
import dev.morphia.annotations.IdField
import dev.morphia.annotations.Reference
import dev.morphia.mapping.PropertyDiscovery
import dev.morphia.mapping.conventions.DiscoveryRules
import java.lang.reflect.Modifier
import java.util.function.Function
import javax.annotation.processing.ProcessingEnvironment
import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.ArrayType
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * What an accessor returns: a plain path, a list or map of plain values, or another mapped type's
 * nodes.
 */
enum class Shape {
    VALUE,
    VALUE_LIST,
    VALUE_MAP,
    ENTITY,
    ENTITY_LIST,
    ENTITY_MAP,
}

/**
 * @param name the Java name
 * @param storedName the name in the database
 * @param target the qualified name of the criteria class to link to, for the ENTITY shapes
 */
data class CriteriaProperty(
    val name: String,
    val storedName: String,
    val shape: Shape,
    val target: String?,
)

/** @param entity the canonical name of the mapped type */
data class CriteriaClass(
    val packageName: String,
    val simpleName: String,
    val entity: String,
    val properties: List<CriteriaProperty>,
) {
    val qualifiedName: String
        get() = if (packageName.isEmpty()) simpleName else "$packageName.$simpleName"
}

/** A property's type doesn't resolve in this round; the type is read again in the next. */
class UnresolvedTypeException(property: String) : RuntimeException(property)

/**
 * Reads a mapped type's properties from the compiler's model, deciding what is a property and what
 * it is stored as with the rules the mappers share.
 *
 * @param local true for a type that is part of this compilation, which is certain to get a criteria
 *   class
 */
@Suppress("DEPRECATION")
class PropertyReader(
    private val env: ProcessingEnvironment,
    private val config: CriteriaConfig,
    private val hierarchy: Hierarchy,
    private val local: (TypeElement) -> Boolean,
) {
    /**
     * A property before its stored name and shape are decided. [elements] carry its annotations: a
     * field, or a getter and then its setter, whose annotation wins when both have one, as in the
     * mappers.
     */
    private class Member(val name: String, val type: TypeMirror, val elements: List<Element>) {
        fun <A : Annotation> annotation(type: Class<A>): A? =
            elements.asReversed().firstNotNullOfOrNull { it.getAnnotation(type) }
    }

    fun read(type: TypeElement): CriteriaClass {
        val members =
            if (config.config.propertyDiscovery() == PropertyDiscovery.FIELDS) fields(type)
            else accessors(type)
        members.firstOrNull { unresolved(it.type) }?.let { throw UnresolvedTypeException(it.name) }
        val idField =
            hierarchy.declaring(type, IdField::class.java)?.getAnnotation(IdField::class.java)
        val idProperty =
            DiscoveryRules.idFieldProperty(
                idField,
                members.any { it.annotation(Id::class.java) != null },
                members.map { it.name },
                env.elementUtils.getBinaryName(type).toString(),
            )
        val properties =
            members.map { member ->
                val stored =
                    if (member.name == idProperty) "_id"
                    else
                        DiscoveryRules.mappedName(
                            config.config,
                            Function<Class<out Annotation>, Annotation?> { member.annotation(it) },
                            member.name,
                        )
                if (stored.isNotEmpty() && stored.all { it in '0'..'9' }) {
                    throw CriteriaException(
                        "Property '${member.name}' of ${type.qualifiedName} is stored as '$stored', " +
                            "which MongoDB reads as an array index"
                    )
                }
                val target = target(member)
                CriteriaProperty(
                    member.name,
                    stored,
                    if (target == null) Shape.VALUE else Shape.ENTITY,
                    target,
                )
            }
        return CriteriaClass(
            env.elementUtils.getPackageOf(type).qualifiedName.toString(),
            simpleName(type),
            type.qualifiedName.toString(),
            properties,
        )
    }

    /** The qualified name of the criteria class generated for a mapped type. */
    fun criteriaClass(type: TypeElement): String {
        val packageName = env.elementUtils.getPackageOf(type).qualifiedName.toString()
        return if (packageName.isEmpty()) simpleName(type) else packageName + "." + simpleName(type)
    }

    private fun simpleName(type: TypeElement): String =
        Names.criteriaClass(
            generateSequence(type) { it.enclosingElement as? TypeElement }
                .map { it.simpleName.toString() }
                .toList()
                .reversed()
        )

    private fun fields(type: TypeElement): List<Member> =
        type.enclosedElements
            .filter { it.kind == ElementKind.FIELD }
            .filterNot { field ->
                DiscoveryRules.isIgnoredField(
                    flags(field),
                    field.annotationMirrors.map {
                        (it.annotationType.asElement() as TypeElement).qualifiedName.toString()
                    },
                )
            }
            .map { Member(it.simpleName.toString(), it.asType(), listOf(it)) }

    private fun accessors(type: TypeElement): List<Member> =
        DiscoveryRules.accessorPairs(
                type.enclosedElements.filterIsInstance<ExecutableElement>().filter {
                    it.kind == ElementKind.METHOD
                },
                { it.simpleName.toString() },
                { flags(it) },
            )
            .map { Member(it.property(), it.getter().returnType, listOf(it.getter(), it.setter())) }

    /**
     * True for a type the compiler can't resolve yet, such as one another processor is about to
     * generate.
     */
    private fun unresolved(type: TypeMirror): Boolean =
        type.kind == TypeKind.ERROR ||
            (type is DeclaredType && type.typeArguments.any(::unresolved)) ||
            (type is ArrayType && unresolved(type.componentType))

    private fun flags(element: Element): Int =
        (if (javax.lang.model.element.Modifier.STATIC in element.modifiers) Modifier.STATIC
        else 0) or
            (if (javax.lang.model.element.Modifier.TRANSIENT in element.modifiers)
                Modifier.TRANSIENT
            else 0)

    /** The criteria class a property leads to, or null if it is a plain path. */
    private fun target(member: Member): String? {
        if (member.annotation(Reference::class.java) != null) {
            return null
        }
        val type = env.typeUtils.asElement(member.type) as? TypeElement ?: return null
        return if (hierarchy.isMapped(type) && local(type)) criteriaClass(type) else null
    }
}

package dev.morphia.critter.criteria

import dev.morphia.annotations.ExternalEntity
import dev.morphia.annotations.Id
import dev.morphia.annotations.IdField
import dev.morphia.annotations.Property
import dev.morphia.annotations.Reference
import dev.morphia.mapping.MappingException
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
import javax.lang.model.type.ExecutableType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType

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
 * @param standIns the `@ExternalEntity` stand-ins of this compilation, by the qualified name of
 *   their target
 * @param warn reports a warning on an element
 */
@Suppress("DEPRECATION")
class PropertyReader(
    private val env: ProcessingEnvironment,
    private val config: CriteriaConfig,
    private val hierarchy: Hierarchy,
    private val local: (TypeElement) -> Boolean,
    private val standIns: Map<String, List<TypeElement>>,
    private val warn: (String, Element) -> Unit,
) {
    private val types = env.typeUtils
    private val elements = env.elementUtils
    private val collection = elements.getTypeElement("java.util.Collection")
    private val map = elements.getTypeElement("java.util.Map")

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
        if (
            generateSequence(type) { types.asElement(it.superclass) as? TypeElement }
                .any { it.superclass.kind == TypeKind.ERROR }
        ) {
            throw UnresolvedTypeException("superclass")
        }
        members
            .firstOrNull { unresolved(it.type) || concreteClass(it)?.let(::unresolved) == true }
            ?.let { throw UnresolvedTypeException(it.name) }
        val idField =
            hierarchy.declaring(type, IdField::class.java)?.getAnnotation(IdField::class.java)
        val idProperty =
            DiscoveryRules.idFieldProperty(
                idField,
                members.any { it.annotation(Id::class.java) != null },
                members.map { it.name },
                elements.getBinaryName(standInTarget(type) ?: type).toString(),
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
                val (shape, target) = shape(member, type)
                CriteriaProperty(member.name, stored, shape, target)
            }
        return CriteriaClass(
            elements.getPackageOf(type).qualifiedName.toString(),
            simpleName(type),
            type.qualifiedName.toString(),
            properties,
        )
    }

    /** The qualified name of the criteria class generated for a mapped type. */
    fun criteriaClass(type: TypeElement): String {
        val packageName = elements.getPackageOf(type).qualifiedName.toString()
        return if (packageName.isEmpty()) simpleName(type) else packageName + "." + simpleName(type)
    }

    /** The type an `@ExternalEntity` stand-in describes, or null if the type isn't a stand-in. */
    fun standInTarget(type: TypeElement): TypeElement? {
        val declaring = hierarchy.declaring(type, ExternalEntity::class.java) ?: return null
        return classMember(declaring, ExternalEntity::class.java, "target")?.let {
            types.asElement(it) as? TypeElement
        }
    }

    private fun simpleName(type: TypeElement): String =
        Names.criteriaClass(
            generateSequence(type) { it.enclosingElement as? TypeElement }
                .map { it.simpleName.toString() }
                .toList()
                .reversed()
        )

    /**
     * The type and its superclasses, mapped or not, nearest first: the order both mappers discover
     * in.
     */
    private fun chain(type: TypeElement) = listOf(type) + hierarchy.superclasses(type)

    /**
     * The nearest superclass that is extended without its type arguments, if the type or a class
     * between them extends one: the compiler shows the type the members of that class and of every
     * class above it erased.
     */
    private fun rawSuperclass(type: TypeElement): TypeElement? {
        var current = type
        while (true) {
            val mirror = current.superclass as? DeclaredType ?: return null
            current = types.asElement(mirror) as? TypeElement ?: return null
            if (current.typeParameters.isNotEmpty() && mirror.typeArguments.isEmpty()) {
                return current
            }
        }
    }

    /**
     * A member's type as the mapped type sees it, with the superclasses' type arguments filled in.
     * Members at or above a raw superclass are resolved against that class's own declaration, so
     * its type variables stay variables, which the mappers read as `Object`, while arguments fixed
     * further up still apply.
     */
    private fun memberType(type: TypeElement, owner: TypeElement, member: Element): TypeMirror {
        val raw = rawSuperclass(type)
        val viewpoint = if (raw != null && owner in chain(raw)) raw else type
        val resolved = types.asMemberOf(viewpoint.asType() as DeclaredType, member)
        return if (resolved is ExecutableType) resolved.returnType else resolved
    }

    private fun fields(type: TypeElement): List<Member> {
        val declared = mutableMapOf<String, TypeElement>()
        val members = mutableListOf<Member>()
        for (owner in chain(type)) {
            for (field in owner.enclosedElements.filter { it.kind == ElementKind.FIELD }) {
                val annotations =
                    field.annotationMirrors.map {
                        (it.annotationType.asElement() as TypeElement).qualifiedName.toString()
                    }
                if (DiscoveryRules.isIgnoredField(flags(field), annotations)) {
                    continue
                }
                val name = field.simpleName.toString()
                val shadowing = declared.putIfAbsent(name, owner)
                if (shadowing != null) {
                    // both mappers reject it
                    throw MappingException(
                        "Field '$name' in ${elements.getBinaryName(shadowing)} shadows a field in " +
                            "${elements.getBinaryName(owner)}"
                    )
                }
                members += Member(name, memberType(type, owner, field), listOf(field))
            }
        }
        return members
    }

    private fun accessors(type: TypeElement): List<Member> {
        // a subclass's pair hides a superclass's for the same property
        val members = linkedMapOf<String, Member>()
        for (owner in chain(type)) {
            val methods =
                owner.enclosedElements.filterIsInstance<ExecutableElement>().filter {
                    it.kind == ElementKind.METHOD
                }
            for (pair in
                DiscoveryRules.accessorPairs(
                    methods,
                    { it.simpleName.toString() },
                    { flags(it) },
                )) {
                members.computeIfAbsent(pair.property()) {
                    val getter = pair.getter()
                    Member(it, memberType(type, owner, getter), listOf(getter, pair.setter()))
                }
            }
        }
        return members.values.toList()
    }

    /**
     * True for a type the compiler can't resolve yet, such as one another processor is about to
     * generate.
     */
    private fun unresolved(type: TypeMirror): Boolean =
        type.kind == TypeKind.ERROR ||
            (type is DeclaredType && type.typeArguments.any(::unresolved)) ||
            (type is WildcardType &&
                listOfNotNull(type.extendsBound, type.superBound).any(::unresolved)) ||
            (type is ArrayType && unresolved(type.componentType))

    private fun flags(element: Element): Int =
        (if (javax.lang.model.element.Modifier.STATIC in element.modifiers) Modifier.STATIC
        else 0) or
            (if (javax.lang.model.element.Modifier.TRANSIENT in element.modifiers)
                Modifier.TRANSIENT
            else 0)

    /** What a property's accessor returns, and the criteria class it leads to if any. */
    private fun shape(member: Member, owner: TypeElement): Pair<Shape, String?> {
        if (member.annotation(Reference::class.java) != null) {
            return Shape.VALUE to null
        }
        // a concrete container class says how to build a declared container, not what is in it
        val type =
            bound(
                concreteClass(member)?.takeUnless { isContainer(it) && isContainer(member.type) }
                    ?: member.type
            )
        fun link(element: TypeMirror?): String? {
            val type = element?.let(::bound) ?: return null
            // an element type inferred through a container subclass, not yet generated
            if (unresolved(type)) {
                throw UnresolvedTypeException(member.name)
            }
            return target(type, member, owner)
        }
        return when {
            type is ArrayType ->
                if (type.componentType.kind == TypeKind.BYTE) Shape.VALUE to null
                else
                    link(type.componentType)?.let { Shape.ENTITY_LIST to it }
                        ?: (Shape.VALUE_LIST to null)
            type !is DeclaredType -> Shape.VALUE to null
            isA(type, collection) ->
                link(argument(type, collection, 0))?.let { Shape.ENTITY_LIST to it }
                    ?: (Shape.VALUE_LIST to null)
            isA(type, map) ->
                link(argument(type, map, 1))?.let { Shape.ENTITY_MAP to it }
                    ?: (Shape.VALUE_MAP to null)
            else -> target(type, member, owner)?.let { Shape.ENTITY to it } ?: (Shape.VALUE to null)
        }
    }

    /**
     * The type `@Property(concreteClass = ...)` gives a property, or null if it gives none. As in
     * the mappers, a setter's `@Property` replaces the getter's whole.
     */
    private fun concreteClass(member: Member): TypeMirror? =
        member.elements
            .asReversed()
            .firstOrNull { it.getAnnotation(Property::class.java) != null }
            ?.let { classMember(it, Property::class.java, "concreteClass") }
            ?.takeUnless {
                (types.asElement(it) as? TypeElement)
                    ?.qualifiedName
                    ?.contentEquals("java.lang.Object") == true
            }

    /**
     * A concrete collection or map class says how to build the container, not what is in it: the
     * declared type still names the elements.
     */
    private fun isContainer(type: TypeMirror) = isA(type, collection) || isA(type, map)

    private fun isA(type: TypeMirror, generic: TypeElement) =
        type is DeclaredType &&
            types.isAssignable(types.erasure(type), types.erasure(generic.asType()))

    /** A wildcard's upper bound; any other type as it is. An unbounded wildcard is `Object`. */
    private fun bound(type: TypeMirror): TypeMirror =
        if (type is WildcardType)
            type.extendsBound ?: elements.getTypeElement("java.lang.Object").asType()
        else type

    /** The type argument a type gives [generic], one of its supertypes; null for a raw type. */
    private fun argument(type: TypeMirror, generic: TypeElement, index: Int): TypeMirror? {
        if (type is DeclaredType && types.asElement(type) == generic) {
            return type.typeArguments.getOrNull(index)
        }
        return types.directSupertypes(type).firstNotNullOfOrNull { argument(it, generic, index) }
    }

    /**
     * The criteria class a type leads to, or null if a property of that type is a plain path: a
     * mapped type of this compilation, else the one stand-in this compilation has for the type,
     * else a dependency's mapped type whose criteria class is on the classpath. Only a declared
     * type itself is linked, never a nested container.
     */
    private fun target(type: TypeMirror, member: Member, owner: TypeElement): String? {
        val element =
            (type as? DeclaredType)?.let { types.asElement(it) as? TypeElement } ?: return null
        // a collection or map class is stored as an array or a document of its entries, whatever it
        // is annotated with
        if (isContainer(type)) {
            return null
        }
        val mapped = hierarchy.isMapped(element)
        if (mapped && local(element)) {
            return criteriaClass(element)
        }
        val candidates = standIns[element.qualifiedName.toString()].orEmpty()
        if (candidates.size == 1) {
            return criteriaClass(candidates.single())
        }
        if (candidates.size > 1) {
            val names = candidates.map { it.qualifiedName.toString() }.sorted().joinToString(", ")
            warn(
                "${element.qualifiedName} has more than one stand-in ($names); " +
                    "'${member.name}' of ${owner.qualifiedName} is a plain path",
                member.elements.first(),
            )
            return null
        }
        return if (mapped) criteriaClass(element).takeIf { elements.getTypeElement(it) != null }
        else null
    }

    /**
     * An annotation member that holds a class, which has to be read as a mirror; null unless given
     * explicitly.
     */
    private fun classMember(
        element: Element,
        annotation: Class<out Annotation>,
        member: String,
    ): TypeMirror? {
        val mirror =
            element.annotationMirrors.firstOrNull {
                (it.annotationType.asElement() as TypeElement)
                    .qualifiedName
                    .contentEquals(annotation.name)
            }
        val value =
            mirror
                ?.elementValues
                ?.entries
                ?.firstOrNull { it.key.simpleName.contentEquals(member) }
                ?.value
        val held = value?.value
        if (held != null && held !is TypeMirror) {
            // the compiler stands "<error>" in for a class it can't resolve yet
            throw UnresolvedTypeException(member)
        }
        return held as? TypeMirror
    }
}

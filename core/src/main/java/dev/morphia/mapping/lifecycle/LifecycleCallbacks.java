package dev.morphia.mapping.lifecycle;

import java.lang.annotation.Annotation;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.mongodb.lang.Nullable;

import dev.morphia.Datastore;
import dev.morphia.EntityListener;
import dev.morphia.annotations.PostLoad;
import dev.morphia.annotations.PostPersist;
import dev.morphia.annotations.PreLoad;
import dev.morphia.annotations.PrePersist;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.mapping.MappingException;
import dev.morphia.mapping.lifecycle.TypedListeners.Handler;
import dev.morphia.sofia.Sofia;

import org.bson.Document;

import static dev.morphia.mapping.Mapper.LIFECYCLE_ANNOTATIONS;
import static java.lang.String.format;

/**
 * An entity's resolved lifecycle callbacks: for each event, the calls to make, in order, and whether the events of each
 * direction need the entity's {@code Document}. Both mappers resolve callbacks with these rules; the reflective mapper
 * describes an entity's annotated methods from its {@code Class}, and critter from its parsed class files.
 * <p>
 * Each event's calls are, in order: the {@code @EntityListeners} classes in declaration order, the entity's annotated
 * methods (superclasses first), the entity's own per-event listener interface, then the configured global listeners in
 * configuration order. The entity's own callbacks are part of the chain only if one of them applies to the type. A
 * listener call checks each entity against its method's type argument, so a listener that accepts only a subtype, or an
 * interface a proxy adds, doesn't make the type need the {@code Document}.
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public final class LifecycleCallbacks {
    private static final String DOCUMENT = Document.class.descriptorString();
    private static final String DATASTORE = Datastore.class.descriptorString();

    private final Class<?> entityType;
    private final List<EntityListener<?>> entityListeners;
    private final List<MethodCall> methods;
    private final List<? extends EntityListener<?>> globalListeners;
    private final Map<Class<? extends Annotation>, List<Call>> calls = new HashMap<>();
    private final Set<Class<? extends Annotation>> handled = new HashSet<>();
    private final boolean persistNeedsDocument;
    private final boolean loadNeedsDocument;

    private LifecycleCallbacks(Class<?> entityType, List<EntityListener<?>> entityListeners, List<MethodCall> methods,
            List<? extends EntityListener<?>> globalListeners, Class<?> globalType) {
        this.entityType = entityType;
        this.entityListeners = entityListeners;
        this.methods = methods;
        this.globalListeners = globalListeners;
        for (Class<? extends Annotation> event : LIFECYCLE_ANNOTATIONS) {
            List<Call> list = new ArrayList<>();
            boolean applies = listeners(list, entityListeners, event, entityType);
            for (MethodCall method : methods) {
                if (method.method().event().equals(event)) {
                    list.add(method);
                    applies = true;
                }
            }
            // the entity is called whatever its interface's type argument: the call checks each entity
            Handler own = TypedListeners.handler(entityType, event);
            if (own != null) {
                list.add(new ListenerCall(null, event, own, own.document() && own.entityType().isAssignableFrom(entityType)));
                applies = true;
            }
            if (!applies) {
                // the entity's own callbacks run only when one of them applies to the type
                list.clear();
            }
            if (listeners(list, globalListeners, event, globalType)) {
                applies = true;
            }
            calls.put(event, List.copyOf(list));
            if (applies) {
                handled.add(event);
            }
        }
        persistNeedsDocument = usesDocument(PrePersist.class) || usesDocument(PostPersist.class);
        loadNeedsDocument = usesDocument(PreLoad.class) || usesDocument(PostLoad.class);
    }

    /**
     * Resolves an entity's own callbacks, without any global listeners.
     *
     * @param entityType      the entity
     * @param entityListeners the instances of its {@code @EntityListeners} classes, in declaration order
     * @param methods         its annotated methods, bound with {@link #bind(Class, List)}
     * @return the callbacks
     * @throws MappingException if the entity implements two listener interfaces for one event
     */
    public static LifecycleCallbacks resolve(Class<?> entityType, List<EntityListener<?>> entityListeners,
            List<MethodCall> methods) {
        return new LifecycleCallbacks(entityType, List.copyOf(entityListeners), List.copyOf(methods), List.of(), entityType);
    }

    /**
     * @param entityType the entity
     * @return no callbacks: for a model whose callbacks were never resolved
     */
    public static LifecycleCallbacks none(Class<?> entityType) {
        return new LifecycleCallbacks(Object.class, List.of(), List.of(), List.of(), entityType);
    }

    /**
     * @param globalListeners the configured global listeners, in configuration order
     * @param type            the type the global listeners are checked against
     * @return these callbacks followed by the global listeners'
     */
    public LifecycleCallbacks withGlobals(List<? extends EntityListener<?>> globalListeners, Class<?> type) {
        return new LifecycleCallbacks(entityType, entityListeners, methods, globalListeners, type);
    }

    /**
     * @return the global listeners these callbacks were resolved with
     */
    public List<? extends EntityListener<?>> globalListeners() {
        return globalListeners;
    }

    /**
     * @param event the lifecycle event annotation
     * @return true if a call for the event may apply to entities of the type or of one of its subtypes, so the event
     *         needs handling
     */
    public boolean handles(Class<? extends Annotation> event) {
        return handled.contains(event);
    }

    /**
     * @param event the lifecycle event annotation
     * @return the event's calls, in order; empty if nothing handles it. A listener call checks each entity against its
     *         method's type argument.
     */
    public List<Call> calls(Class<? extends Annotation> event) {
        List<Call> list = calls.get(event);
        return list != null ? list : List.of();
    }

    /**
     * @param event the lifecycle event annotation
     * @return true if a call for the event takes the {@code Document} for every entity of the type
     */
    public boolean usesDocument(Class<? extends Annotation> event) {
        return calls(event).stream().anyMatch(Call::needsDocument);
    }

    /**
     * @return true if a {@code PrePersist} or {@code PostPersist} call needs the {@code Document}
     */
    public boolean persistNeedsDocument() {
        return persistNeedsDocument;
    }

    /**
     * @return true if a {@code PreLoad} or {@code PostLoad} call needs the {@code Document}
     */
    public boolean loadNeedsDocument() {
        return loadNeedsDocument;
    }

    /**
     * Makes the event's calls.
     *
     * @param event     the lifecycle event annotation
     * @param entity    the entity
     * @param document  the document, or null when no call for the event takes one
     * @param datastore the datastore
     */
    public void invoke(Class<? extends Annotation> event, Object entity, @Nullable Document document, Datastore datastore) {
        for (Call call : calls(event)) {
            call.invoke(entity, document, datastore);
        }
    }

    /**
     * Adds a call for each listener implementing the event's interface. One whose type argument doesn't fit the type is
     * still called, as the call checks each entity: a proxy or subclass may implement an interface its mapped type doesn't.
     *
     * @return true if one of the listeners may accept entities of the type or of one of its subtypes
     */
    private static boolean listeners(List<Call> list, List<? extends EntityListener<?>> listeners,
            Class<? extends Annotation> event, Class<?> type) {
        boolean applies = false;
        for (EntityListener<?> listener : listeners) {
            Handler handler = TypedListeners.handler(listener.getClass(), event);
            if (handler != null) {
                list.add(new ListenerCall(listener, event, handler,
                        handler.document() && handler.entityType().isAssignableFrom(type)));
                applies |= handler.mayAccept(type);
            }
        }
        return applies;
    }

    /**
     * What a callback method's parameter is given.
     */
    public enum Argument {
        ENTITY,
        DOCUMENT,
        DATASTORE;

        /**
         * @param descriptor the parameter's type descriptor
         * @return what the parameter is given: the {@code Document} or {@code Datastore} if it's one, otherwise the entity
         */
        static Argument of(String descriptor) {
            return descriptor.equals(LifecycleCallbacks.DOCUMENT) ? DOCUMENT
                    : descriptor.equals(LifecycleCallbacks.DATASTORE) ? DATASTORE
                            : ENTITY;
        }
    }

    /**
     * A method a class declares, as read from its {@code Class} or its class file.
     *
     * @param name        the name
     * @param descriptor  the descriptor
     * @param isStatic    whether it's static
     * @param annotations the descriptors of its runtime-visible annotations' types
     */
    public record DeclaredMethod(String name, String descriptor, boolean isStatic, Collection<String> annotations) {
    }

    /**
     * An entity method annotated for a lifecycle event.
     *
     * @param event          the lifecycle event annotation
     * @param declaringClass the name of the class declaring it: the entity or one of its superclasses
     * @param name           the method's name
     * @param descriptor     the method's descriptor
     */
    public record CallbackMethod(Class<? extends Annotation> event, String declaringClass, String name, String descriptor) {
        /**
         * @return what each of the method's parameters is given
         */
        public List<Argument> arguments() {
            return MethodTypeDesc.ofDescriptor(descriptor).parameterList().stream()
                    .map(ClassDesc::descriptorString)
                    .map(Argument::of)
                    .toList();
        }
    }

    /**
     * Finds an entity's annotated lifecycle methods: the non-static methods declared by the entity and its superclasses,
     * up to {@code Object}, superclasses first, and within a class ordered by name then descriptor. A method annotated for
     * several events is a callback for each. A method a subclass overrides is listed for both classes, as both are
     * annotated, and each call dispatches to the override.
     *
     * @param type     the entity
     * @param declared reads the methods a class declares
     * @return the methods, in the order they're called for their events
     */
    public static List<CallbackMethod> callbackMethods(Class<?> type, Function<Class<?>, List<DeclaredMethod>> declared) {
        List<Class<?>> hierarchy = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            hierarchy.add(0, current);
        }
        List<CallbackMethod> callbacks = new ArrayList<>();
        for (Class<?> current : hierarchy) {
            List<DeclaredMethod> methods = new ArrayList<>(declared.apply(current));
            methods.sort(Comparator.comparing(DeclaredMethod::name).thenComparing(DeclaredMethod::descriptor));
            for (DeclaredMethod method : methods) {
                if (!method.isStatic()) {
                    for (Class<? extends Annotation> event : LIFECYCLE_ANNOTATIONS) {
                        if (method.annotations().contains(event.descriptorString())) {
                            callbacks.add(new CallbackMethod(event, current.getName(), method.name(), method.descriptor()));
                        }
                    }
                }
            }
        }
        return callbacks;
    }

    /**
     * Reads the methods a class declares through reflection, for the reflective mapper.
     *
     * @param type the class
     * @return its methods
     */
    public static List<DeclaredMethod> declaredMethods(Class<?> type) {
        List<DeclaredMethod> methods = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            methods.add(new DeclaredMethod(method.getName(), descriptor(method), Modifier.isStatic(method.getModifiers()),
                    Arrays.stream(method.getDeclaredAnnotations()).map(a -> a.annotationType().descriptorString()).toList()));
        }
        return methods;
    }

    /**
     * @param name the name of a lifecycle event annotation
     * @return the annotation
     */
    public static Class<? extends Annotation> event(String name) {
        for (Class<? extends Annotation> event : LIFECYCLE_ANNOTATIONS) {
            if (event.getName().equals(name)) {
                return event;
            }
        }
        throw new IllegalArgumentException("Not a lifecycle event: " + name);
    }

    /**
     * Finds the methods to call for an entity's callback methods.
     *
     * @param type    the entity
     * @param methods its callback methods
     * @return the calls
     * @throws IllegalStateException if a method isn't declared where its description says
     */
    public static List<MethodCall> bind(Class<?> type, List<CallbackMethod> methods) {
        List<MethodCall> calls = new ArrayList<>();
        for (CallbackMethod callback : methods) {
            calls.add(new MethodCall(callback, method(type, callback), callback.arguments()));
        }
        return calls;
    }

    private static Method method(Class<?> type, CallbackMethod callback) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            if (current.getName().equals(callback.declaringClass())) {
                for (Method method : current.getDeclaredMethods()) {
                    if (method.getName().equals(callback.name()) && descriptor(method).equals(callback.descriptor())) {
                        method.setAccessible(true);
                        return method;
                    }
                }
            }
        }
        throw new IllegalStateException("No method %s%s in %s".formatted(callback.name(), callback.descriptor(),
                callback.declaringClass()));
    }

    private static String descriptor(Method method) {
        return MethodType.methodType(method.getReturnType(), method.getParameterTypes()).toMethodDescriptorString();
    }

    /**
     * @param listenerType an {@code @EntityListeners} class
     * @return a new instance of it
     * @throws MappingException if it implements none of the per-event listener interfaces, or two for one event, declares
     *                          annotated lifecycle methods, or has no no-argument constructor or can't be created with it
     */
    public static EntityListener<?> create(Class<? extends EntityListener<?>> listenerType) {
        List<CallbackMethod> annotated = callbackMethods(listenerType, LifecycleCallbacks::declaredMethods);
        if (!annotated.isEmpty()) {
            CallbackMethod method = annotated.get(0);
            throw new MappingException(Sofia.annotatedListenerMethod(listenerType.getName(), method.name(),
                    method.event().getSimpleName()));
        }
        if (!TypedListeners.handlesAny(listenerType)) {
            throw new MappingException(Sofia.noLifecycleMethods(listenerType.getName()));
        }
        Constructor<? extends EntityListener<?>> constructor;
        try {
            constructor = listenerType.getDeclaredConstructor();
        } catch (NoSuchMethodException e) {
            throw new MappingException(Sofia.noargConstructorNotFound(listenerType), e);
        }
        try {
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            Throwable cause = e instanceof InvocationTargetException target && target.getCause() != null ? target.getCause() : e;
            throw new MappingException(Sofia.cannotInstantiate(listenerType.getName(), cause.getMessage()), cause);
        }
    }

    /**
     * One call in an event's chain.
     */
    public sealed interface Call permits MethodCall, ListenerCall {
        /**
         * @return true if the call takes the {@code Document} for every entity of the type it was resolved for
         */
        boolean needsDocument();

        /**
         * Makes the call.
         *
         * @param entity    the entity
         * @param document  the document, or null when no call for the event takes one
         * @param datastore the datastore
         */
        void invoke(Object entity, @Nullable Document document, Datastore datastore);
    }

    /**
     * A call to one of the entity's annotated methods.
     *
     * @param method    the method's description
     * @param target    the method
     * @param arguments what each of its parameters is given
     */
    public record MethodCall(CallbackMethod method, Method target, List<Argument> arguments) implements Call {
        @Override
        public boolean needsDocument() {
            return arguments.contains(Argument.DOCUMENT);
        }

        @Override
        public void invoke(Object entity, @Nullable Document document, Datastore datastore) {
            Object[] values = new Object[arguments.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = switch (arguments.get(i)) {
                    case DOCUMENT -> document;
                    case DATASTORE -> datastore;
                    case ENTITY -> entity;
                };
            }
            try {
                target.invoke(entity, values);
            } catch (IllegalArgumentException | ReflectiveOperationException e) {
                throw failure(target, entity, e);
            }
        }

        private static RuntimeException failure(Method method, Object entity, Exception e) {
            if (e instanceof IllegalArgumentException && "object is not an instance of declaring class".equals(e.getMessage())) {
                return new RuntimeException(format("%s is not an instance of the method's type: %s",
                        entity.getClass().getName(), method.getDeclaringClass().getName()), e);
            }
            return new RuntimeException("Failed to invoke method: " + method, e);
        }
    }

    /**
     * A call to a per-event listener interface's method.
     *
     * @param listener      the listener, or null for the entity's own interface, called on the entity itself
     * @param event         the lifecycle event annotation
     * @param handler       the listener class's method for the event
     * @param needsDocument true if the method takes the {@code Document} and accepts every entity of the type
     */
    public record ListenerCall(@Nullable EntityListener<?> listener, Class<? extends Annotation> event, Handler handler,
            boolean needsDocument) implements Call {
        @Override
        public void invoke(Object entity, @Nullable Document document, Datastore datastore) {
            // checks the entity against the method's type argument
            TypedListeners.invoke(listener != null ? listener : entity, event, entity, document, datastore);
        }
    }
}

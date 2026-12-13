package dev.morphia.mapping;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import dev.morphia.Datastore;
import dev.morphia.EntityListener;
import dev.morphia.PostLoadDocumentListener;
import dev.morphia.PrePersistListener;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.EntityListeners;
import dev.morphia.annotations.ExternalEntity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.PostLoad;
import dev.morphia.annotations.PostPersist;
import dev.morphia.annotations.PreLoad;
import dev.morphia.annotations.PrePersist;
import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.critter.CritterEntityModel;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.Argument;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.Call;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.ListenerCall;
import dev.morphia.mapping.lifecycle.LifecycleCallbacks.MethodCall;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Both mappers resolve the same callback chain: critter from the entity's class files, the reflective mapper from its
 * {@code Class}.
 */
public class TestLifecycleCallbacks {
    private static final Global GLOBAL = new Global();
    private static final CircleLoader CIRCLE_LOADER = new CircleLoader();

    @Test
    void resolvesTheChainInOrder() {
        for (Function<MorphiaConfig, Mapper> mapper : mappers()) {
            LifecycleCallbacks callbacks = callbacks(mapper, Ordered.class);
            String prefix = Base.class.getName();
            String entity = Ordered.class.getName();
            assertEquals(List.of(
                    "listener " + First.class.getName(),
                    "listener " + Second.class.getName(),
                    "method " + prefix + ".audit [ENTITY]",
                    "method " + prefix + ".stamp [DATASTORE, DOCUMENT]",
                    "method " + entity + ".alpha []",
                    "method " + entity + ".stamp [DATASTORE, DOCUMENT]",
                    "method " + entity + ".zulu []",
                    "listener entity",
                    "listener " + Global.class.getName(),
                    "listener " + Global.class.getName()),
                    describe(callbacks.calls(PrePersist.class)), "PrePersist: @EntityListeners, superclass methods, the entity's "
                            + "methods by name, its own interface, then each global listener, duplicates kept");
            assertEquals(List.of("method " + entity + ".loaded [ENTITY, DOCUMENT]", "listener " + CircleLoader.class.getName()),
                    describe(callbacks.calls(PostLoad.class)), "a global listener is called, and checks each entity");
            assertTrue(callbacks.handles(PrePersist.class));
            assertTrue(callbacks.handles(PostLoad.class));
            assertFalse(callbacks.handles(PreLoad.class));
            assertEquals(List.of(), describe(callbacks.calls(PreLoad.class)), "an event with no handlers");
            assertEquals(List.of(), describe(callbacks.calls(PostPersist.class)), "an event with no handlers");
            assertTrue(callbacks.persistNeedsDocument());
            assertTrue(callbacks.loadNeedsDocument());
        }
    }

    @Test
    void aSubtypeListenerDoesNotForceItsSiblingsOntoTheDocument() {
        for (Function<MorphiaConfig, Mapper> mapper : mappers()) {
            LifecycleCallbacks shape = callbacks(mapper, Shape.class);
            assertEquals(List.of("listener " + CircleLoader.class.getName()), describe(shape.calls(PostLoad.class)),
                    "a listener for a subtype may be called for the base type's entities");
            assertFalse(shape.loadNeedsDocument(), "but only a Circle needs the Document");
            assertTrue(callbacks(mapper, Circle.class).loadNeedsDocument());

            LifecycleCallbacks square = callbacks(mapper, Square.class);
            assertFalse(square.handles(PostLoad.class), "nothing for a sibling to handle");
            assertFalse(square.loadNeedsDocument());
            assertFalse(square.persistNeedsDocument());
        }
    }

    @Test
    void aListenerForAnInterfaceTheTypeLacksIsCheckedForEachEntity() {
        for (Function<MorphiaConfig, Mapper> factory : mappers()) {
            MarkerListener listener = new MarkerListener();
            Mapper mapper = factory.apply(MorphiaConfig.load().listeners(List.of(listener)));
            EntityModel model = mapper.mapEntity(Shape.class);
            LifecycleCallbacks callbacks = model.lifecycle(mapper.getGlobalListeners());
            assertFalse(callbacks.handles(PrePersist.class), "no Shape implements Marker");

            // a proxy, say, may implement an interface its mapped type doesn't
            callbacks.invoke(PrePersist.class, new MarkedShape(), null, null);
            callbacks.invoke(PrePersist.class, new Shape(), null, null);
            assertEquals(List.of(MarkedShape.class), listener.seen);
        }
    }

    @Test
    void anExternalEntitysCallbacksAreTheTargets() {
        for (Function<MorphiaConfig, Mapper> factory : mappers()) {
            Mapper mapper = factory.apply(MorphiaConfig.load());
            EntityModel original = mapper.mapEntity(StandIn.class);
            // copied after mapping, so the copy carries the original's model rather than discovering its own
            Mapper copy = mapper.copy();
            EntityModel copied = copy.getEntityModel(Target.class);
            assertNotNull(copied, "the copy carries the mapped model");
            assertNotSame(original, copied);
            for (Mapper current : List.of(mapper, copy)) {
                EntityModel model = current.mapEntity(StandIn.class);
                assertEquals(Target.class, model.getType());
                assertEquals(List.of("method " + Target.class.getName() + ".loaded []"),
                        describe(model.lifecycle(current.getGlobalListeners()).calls(PostLoad.class)), current.toString());
            }
        }
    }

    @Test
    void bothMappersResolveIdenticalChains() {
        List<Function<MorphiaConfig, Mapper>> mappers = mappers();
        for (Class<?> type : List.of(Ordered.class, Shape.class, Circle.class, Square.class)) {
            List<String> critter = render(callbacks(mappers.get(0), type));
            List<String> reflection = render(callbacks(mappers.get(1), type));
            assertEquals(reflection, critter, type.getName());
        }
    }

    @Test
    void bindsArgumentsFromTheDescriptor() {
        LifecycleCallbacks.CallbackMethod method = new LifecycleCallbacks.CallbackMethod(PrePersist.class, "x.Y", "m",
                "(Lorg/bson/Document;Ldev/morphia/Datastore;Ljava/lang/Object;)V");
        assertEquals(List.of(Argument.DOCUMENT, Argument.DATASTORE, Argument.ENTITY), method.arguments());
    }

    private static List<Function<MorphiaConfig, Mapper>> mappers() {
        return List.of(config -> new CritterMapper(config.mapper(MapperType.CRITTER)),
                config -> new ReflectiveMapper(config.mapper(MapperType.REFLECTION)));
    }

    private static LifecycleCallbacks callbacks(Function<MorphiaConfig, Mapper> factory, Class<?> type) {
        Mapper mapper = factory.apply(MorphiaConfig.load().listeners(List.of(GLOBAL, GLOBAL, CIRCLE_LOADER)));
        EntityModel model = mapper.mapEntity(type);
        if (mapper instanceof CritterMapper) {
            assertInstanceOf(CritterEntityModel.class, model, "critter generated the model rather than falling back");
        }
        return model.lifecycle(mapper.getGlobalListeners());
    }

    private static List<String> describe(List<Call> calls) {
        List<String> described = new ArrayList<>();
        for (Call call : calls) {
            if (call instanceof MethodCall method) {
                described.add("method " + method.method().declaringClass() + "." + method.method().name() + " "
                        + method.arguments());
            } else {
                EntityListener<?> listener = ((ListenerCall) call).listener();
                described.add("listener " + (listener == null ? "entity" : listener.getClass().getName()));
            }
        }
        return described;
    }

    private static List<String> render(LifecycleCallbacks callbacks) {
        List<String> rendered = new ArrayList<>();
        for (Class<?> event : Mapper.LIFECYCLE_ANNOTATIONS) {
            for (Call call : callbacks.calls(event.asSubclass(java.lang.annotation.Annotation.class))) {
                // @EntityListeners instances belong to each model, so a listener is compared by its class
                rendered.add(event.getSimpleName() + " " + (call instanceof MethodCall method
                        ? method.method() + " " + method.target()
                        : describe(List.of(call)) + " " + ((ListenerCall) call).handler()) + " " + call.needsDocument());
            }
        }
        rendered.add("persist " + callbacks.persistNeedsDocument() + ", load " + callbacks.loadNeedsDocument());
        return rendered;
    }

    public static class First implements PrePersistListener<Object> {
        @Override
        public void prePersist(Object entity, Datastore datastore) {
        }
    }

    public static class Second implements PrePersistListener<Ordered> {
        @Override
        public void prePersist(Ordered entity, Datastore datastore) {
        }
    }

    public static class Global implements PrePersistListener<Ordered> {
        @Override
        public void prePersist(Ordered entity, Datastore datastore) {
        }
    }

    public static class CircleLoader implements PostLoadDocumentListener<Circle> {
        @Override
        public void postLoad(Circle entity, Document document, Datastore datastore) {
        }
    }

    public static class Target {
        ObjectId id;

        @PostLoad
        void loaded() {
        }
    }

    @ExternalEntity(target = Target.class, value = "targets")
    public static class StandIn {
        @Id
        ObjectId id;
    }

    public interface Marker {
    }

    public static class MarkerListener implements PrePersistListener<Marker> {
        final List<Class<?>> seen = new ArrayList<>();

        @Override
        public void prePersist(Marker entity, Datastore datastore) {
            seen.add(entity.getClass());
        }
    }

    public static class MarkedShape extends Shape implements Marker {
    }

    public abstract static class Base {
        @Id
        ObjectId id;

        @PrePersist
        void audit(Base entity) {
        }

        @PrePersist
        void stamp(Datastore datastore, Document document) {
        }

        @PrePersist
        static void ignored() {
        }
    }

    @Entity
    @EntityListeners({ First.class, Second.class })
    public static class Ordered extends Base implements PrePersistListener<Ordered> {
        @PrePersist
        void zulu() {
        }

        @PrePersist
        void alpha() {
        }

        @Override
        @PrePersist
        void stamp(Datastore datastore, Document document) {
        }

        @PostLoad
        void loaded(Ordered self, Document document) {
        }

        @Override
        public void prePersist(Ordered entity, Datastore datastore) {
        }
    }

    @Entity
    public static class Shape {
        @Id
        ObjectId id;
    }

    @Entity
    public static class Circle extends Shape {
    }

    @Entity
    public static class Square extends Shape {
    }
}

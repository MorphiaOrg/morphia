package dev.morphia.test.mapping;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.PostLoad;
import dev.morphia.annotations.PrePersist;
import dev.morphia.annotations.Reference;
import dev.morphia.mapping.lazy.proxy.ReferenceException;

import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static dev.morphia.query.filters.Filters.eq;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

/**
 * References to entities whose ids are stored as another type than their Java type.
 *
 * @see <a href="https://github.com/MorphiaOrg/morphia/issues/4871">#4871</a>
 * @see <a href="https://github.com/MorphiaOrg/morphia/issues/4849">#4849</a>
 */
@Tag("references")
public class TestReferenceStoredIds extends ProxyTestBase {
    private static final List<String> NAMES = List.of("first", "second");

    static Stream<Arguments> nodes() {
        return Stream.of(
                nodes("enum", ColorNode::new, Color.RED, Color.GREEN),
                nodes("LocalDate", DateNode::new, LocalDate.of(2026, 12, 20), LocalDate.of(1969, 7, 20)),
                nodes("short", ShortNode::new, (short) 1, (short) 2),
                nodes("char", CharNode::new, 'a', 'b'),
                nodes("Locale", LocaleNode::new, Locale.CANADA_FRENCH, Locale.GERMANY),
                nodes("byte[]", BytesNode::new, new byte[] { 1, 2 }, new byte[] { 3, 4 }),
                nodes("Binary", BinaryNode::new, new Binary((byte) 5, new byte[] { 1, 2 }), new Binary((byte) 5, new byte[] { 3, 4 })),
                nodes("UUID", UuidNode::new, new UUID(1, 2), new UUID(3, 4)),
                nodes("compound", CompoundNode::new, new RegionId("a"), new RegionId("b")),
                nodes("compound without discriminator", PlainCompoundNode::new, new PlainCompoundId(Color.RED),
                        new PlainCompoundId(Color.GREEN)),
                nodes("lifecycle enum", ListeningColorNode::new, Color.RED, Color.GREEN),
                nodes("lifecycle byte[]", ListeningBytesNode::new, new byte[] { 1, 2 }, new byte[] { 3, 4 }),
                nodes("lifecycle UUID", ListeningUuidNode::new, new UUID(1, 2), new UUID(3, 4)));
    }

    private static <I, N extends StoredIdNode<I>> Arguments nodes(String name, Supplier<N> constructor, I firstId, I secondId) {
        N first = node(constructor.get(), firstId);
        first.name = "first";
        N second = node(constructor.get(), secondId);
        second.name = "second";
        return argumentSet(name, first, second);
    }

    private static <I, N extends StoredIdNode<I>> N node(N node, I id) {
        node.id = id;
        return node;
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testLoadsEveryReference(StoredIdNode<?> first, StoredIdNode<?> second) {
        getDs().save(List.of(first, second));
        EagerIdHolder holder = new EagerIdHolder();
        holder.list = List.of(first, second);
        holder.set = new LinkedHashSet<>(holder.list);
        holder.array = new StoredIdNode[] { first, second };
        holder.map.put("0", first);
        holder.map.put("1", second);
        getDs().save(holder);

        EagerIdHolder loaded = getDs().find(EagerIdHolder.class).first();

        assertNames(NAMES, loaded.list);
        assertNames(NAMES, loaded.set);
        assertNames(NAMES, List.of(loaded.array));
        assertNames(NAMES, loaded.map.values());
        Assertions.assertEquals(List.of("0", "1"), new ArrayList<>(loaded.map.keySet()));
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testLoadsEveryLazyReference(StoredIdNode<?> first, StoredIdNode<?> second) {
        checkForProxyTypes();

        getDs().save(List.of(first, second));
        LazyHolder holder = new LazyHolder();
        holder.fill(first, second);
        getDs().save(holder);

        LazyHolder loaded = getDs().find(LazyHolder.class).first();

        assertIsProxy(loaded.list);
        assertNotFetched(loaded.list);
        assertNames(NAMES, loaded.list);
        assertNames(NAMES, loaded.set);
        assertNames(NAMES, loaded.map.values());
    }

    @Test
    public void testLoadsEveryIdOnlyReference() {
        IdOnlyHolder holder = new IdOnlyHolder();
        holder.colors = List.of(node(new ColorNode(), Color.RED), node(new ColorNode(), Color.GREEN));
        holder.bytes = List.of(node(new BytesNode(), new byte[] { 1 }), node(new BytesNode(), new byte[] { 2 }));
        holder.uuids = List.of(node(new UuidNode(), new UUID(1, 2)), node(new UuidNode(), new UUID(3, 4)));
        holder.color = holder.colors.get(0);
        holder.byteArray = holder.bytes.get(0);
        holder.uuid = holder.uuids.get(0);
        getDs().save(holder.colors);
        getDs().save(holder.bytes);
        getDs().save(holder.uuids);
        getDs().save(holder);

        IdOnlyHolder loaded = getDs().find(IdOnlyHolder.class).first();

        Assertions.assertEquals(2, loaded.colors.size());
        Assertions.assertEquals(2, loaded.bytes.size());
        Assertions.assertEquals(2, loaded.uuids.size());
        Assertions.assertSame(loaded.color, loaded.colors.get(0));
        Assertions.assertSame(loaded.byteArray, loaded.bytes.get(0));
        Assertions.assertSame(loaded.uuid, loaded.uuids.get(0));
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testIgnoresMissing(StoredIdNode<?> first, StoredIdNode<?> second) {
        checkForProxyTypes();
        getDs().save(List.of(first, second));
        IgnoringIdHolder holder = new IgnoringIdHolder();
        holder.list = List.of(first, second);
        holder.set = new LinkedHashSet<>(holder.list);
        holder.array = new StoredIdNode[] { first, second };
        holder.lazyList = holder.list;
        holder.lazySet = holder.set;
        getDs().save(holder);
        getDs().delete(first);

        IgnoringIdHolder loaded = getDs().find(IgnoringIdHolder.class).first();

        List<String> remaining = List.of("second");
        assertNames(remaining, loaded.list);
        assertNames(remaining, loaded.set);
        assertNames(remaining, List.of(loaded.array));
        assertNames(remaining, loaded.lazyList);
        assertNames(remaining, loaded.lazySet);
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testThrowsForMissing(StoredIdNode<?> first, StoredIdNode<?> second) {
        checkForProxyTypes();
        getDs().save(List.of(first, second));
        LazyHolder lazy = new LazyHolder();
        lazy.fill(first, second);
        ListHolder list = new ListHolder();
        list.list = List.of(first, second);
        SetHolder set = new SetHolder();
        set.set = Set.of(first, second);
        ArrayHolder array = new ArrayHolder();
        array.array = new StoredIdNode[] { first, second };
        getDs().save(lazy);
        getDs().save(list);
        getDs().save(set);
        getDs().save(array);
        getDs().delete(first);

        for (Class<?> type : List.of(ListHolder.class, SetHolder.class, ArrayHolder.class)) {
            Assertions.assertThrows(ReferenceException.class, () -> getDs().find(type).first(), type.getSimpleName());
        }
        LazyHolder loaded = getDs().find(LazyHolder.class).first();
        Assertions.assertThrows(ReferenceException.class, () -> loaded.list.get(0));
        Assertions.assertThrows(ReferenceException.class, () -> loaded.set.iterator());
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testRepeatedReferencesShareAnInstance(StoredIdNode<?> first, StoredIdNode<?> second) {
        getDs().save(List.of(first, second));
        SharingHolder holder = new SharingHolder();
        holder.single = first;
        holder.list = List.of(first, second, first);
        holder.map.put("a", first);
        holder.map.put("b", first);
        getDs().save(holder);

        SharingHolder loaded = getDs().find(SharingHolder.class).first();

        assertNames(List.of("first", "second", "first"), loaded.list);
        Assertions.assertSame(loaded.single, loaded.list.get(0));
        Assertions.assertSame(loaded.single, loaded.list.get(2));
        Assertions.assertSame(loaded.single, loaded.map.get("a"));
        Assertions.assertSame(loaded.single, loaded.map.get("b"));
    }

    @ParameterizedTest
    @MethodSource("nodes")
    public void testCycleResolves(StoredIdNode<?> first, StoredIdNode<?> second) {
        getDs().save(List.of(first, second));
        first.next = second;
        second.next = first;
        first.peers = List.of(second, first);
        second.peers = List.of(first, second);
        first.byKey = Map.of("other", second);
        second.byKey = Map.of("other", first);
        getDs().save(List.of(first, second));

        StoredIdNode<?> loaded = getDs().find(first.getClass()).filter(eq("name", "first")).first();

        Assertions.assertEquals("second", loaded.next.name);
        Assertions.assertSame(loaded, loaded.next.next);
        assertNames(List.of("second", "first"), loaded.peers);
        Assertions.assertSame(loaded.next, loaded.peers.get(0));
        Assertions.assertSame(loaded, loaded.peers.get(1));
        Assertions.assertSame(loaded, loaded.next.peers.get(0));
        Assertions.assertSame(loaded.next, loaded.byKey.get("other"));
        Assertions.assertSame(loaded, loaded.next.byKey.get("other"));
    }

    @Test
    public void testIdOnlyUuidCycleResolves() {
        IdOnlyUuidNode node = new IdOnlyUuidNode();
        node.self = node;
        node.peers = List.of(node);
        getDs().save(node);

        IdOnlyUuidNode loaded = getDs().find(IdOnlyUuidNode.class).first();

        Assertions.assertSame(loaded, loaded.self);
        Assertions.assertSame(loaded, loaded.peers.get(0));
    }

    @Test
    public void testLoadingDoesNotRunPersistCallbacksOfIds() {
        CallbackIdNode node = node(new CallbackIdNode(), new CallbackId());
        getDs().save(node);
        ListHolder holder = new ListHolder();
        holder.list = List.of(node);
        getDs().save(holder);
        CallbackId.persists = 0;

        getDs().find(ListHolder.class).first();

        Assertions.assertEquals(0, CallbackId.persists);
    }

    private static void assertNames(List<String> expected, Collection<? extends StoredIdNode> nodes) {
        // iterating rather than calling size(), which a proxy answers from its ids
        List<String> names = new ArrayList<>();
        for (StoredIdNode<?> node : nodes) {
            names.add(node.name);
        }
        Assertions.assertEquals(expected, names);
    }

    private enum Color {
        RED,
        GREEN
    }

    @Entity
    private abstract static class StoredIdNode<I> {
        @Id
        I id;
        String name;
        @Reference
        StoredIdNode<?> next;
        @Reference
        List<StoredIdNode<?>> peers;
        @Reference
        Map<String, StoredIdNode<?>> byKey;
    }

    @Entity
    private static class ColorNode extends StoredIdNode<Color> {
    }

    @Entity
    private static class DateNode extends StoredIdNode<LocalDate> {
    }

    @Entity
    private static class ShortNode extends StoredIdNode<Short> {
    }

    @Entity
    private static class CharNode extends StoredIdNode<Character> {
    }

    @Entity
    private static class LocaleNode extends StoredIdNode<Locale> {
    }

    @Entity
    private static class BytesNode extends StoredIdNode<byte[]> {
    }

    @Entity
    private static class BinaryNode extends StoredIdNode<Binary> {
    }

    @Entity
    private static class UuidNode extends StoredIdNode<UUID> {
    }

    @Entity
    private record RegionId(String region) {
    }

    @Entity(useDiscriminator = false)
    private record PlainCompoundId(Color color) {
    }

    @Entity(useDiscriminator = false)
    private static class CallbackId {
        static int persists;
        String region = "a";

        @PrePersist
        void persisting() {
            persists++;
        }
    }

    @Entity
    private static class CallbackIdNode extends StoredIdNode<CallbackId> {
    }

    @Entity
    private static class CompoundNode extends StoredIdNode<RegionId> {
    }

    @Entity
    private static class PlainCompoundNode extends StoredIdNode<PlainCompoundId> {
    }

    @Entity
    private static class ListeningColorNode extends StoredIdNode<Color> {
        @PostLoad
        void loaded(Document document) {
        }
    }

    @Entity
    private static class ListeningBytesNode extends StoredIdNode<byte[]> {
        @PostLoad
        void loaded(Document document) {
        }
    }

    @Entity
    private static class ListeningUuidNode extends StoredIdNode<UUID> {
        @PostLoad
        void loaded(Document document) {
        }
    }

    @Entity
    private static class IdOnlyUuidNode {
        @Id
        UUID id = new UUID(5, 6);
        @Reference(idOnly = true)
        IdOnlyUuidNode self;
        @Reference(idOnly = true)
        List<IdOnlyUuidNode> peers;
    }

    @Entity
    private static class EagerIdHolder {
        @Id
        long id = 1;
        @Reference
        List<StoredIdNode<?>> list;
        @Reference
        Set<StoredIdNode<?>> set;
        @Reference
        StoredIdNode[] array;
        @Reference
        Map<String, StoredIdNode<?>> map = new LinkedHashMap<>();
    }

    @Entity
    private static class LazyHolder {
        @Id
        long id = 1;
        @Reference(lazy = true)
        List<StoredIdNode<?>> list;
        @Reference(lazy = true)
        Set<StoredIdNode<?>> set;
        @Reference(lazy = true)
        Map<String, StoredIdNode<?>> map = new LinkedHashMap<>();

        void fill(StoredIdNode<?> first, StoredIdNode<?> second) {
            list = List.of(first, second);
            set = new LinkedHashSet<>(list);
            map.put("0", first);
            map.put("1", second);
        }
    }

    @Entity
    private static class IgnoringIdHolder {
        @Id
        long id = 1;
        @Reference(ignoreMissing = true)
        List<StoredIdNode<?>> list;
        @Reference(ignoreMissing = true)
        Set<StoredIdNode<?>> set;
        @Reference(ignoreMissing = true)
        StoredIdNode[] array;
        @Reference(ignoreMissing = true, lazy = true)
        List<StoredIdNode<?>> lazyList;
        @Reference(ignoreMissing = true, lazy = true)
        Set<StoredIdNode<?>> lazySet;
    }

    @Entity
    private static class ListHolder {
        @Id
        long id = 1;
        @Reference
        List<StoredIdNode<?>> list;
    }

    @Entity
    private static class SetHolder {
        @Id
        long id = 1;
        @Reference
        Set<StoredIdNode<?>> set;
    }

    @Entity
    private static class ArrayHolder {
        @Id
        long id = 1;
        @Reference
        StoredIdNode[] array;
    }

    @Entity
    private static class SharingHolder {
        @Id
        long id = 1;
        @Reference
        StoredIdNode<?> single;
        @Reference
        List<StoredIdNode<?>> list;
        @Reference
        Map<String, StoredIdNode<?>> map = new LinkedHashMap<>();
    }

    @Entity
    private static class IdOnlyHolder {
        @Id
        long id = 1;
        @Reference(idOnly = true)
        List<ColorNode> colors;
        @Reference(idOnly = true)
        List<BytesNode> bytes;
        @Reference(idOnly = true)
        List<UuidNode> uuids;
        @Reference(idOnly = true)
        ColorNode color;
        @Reference(idOnly = true)
        BytesNode byteArray;
        @Reference(idOnly = true)
        UuidNode uuid;
    }
}

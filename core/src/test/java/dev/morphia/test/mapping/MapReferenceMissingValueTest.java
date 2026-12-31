package dev.morphia.test.mapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.annotations.Reference;
import dev.morphia.mapping.lazy.proxy.ReferenceException;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;

/**
 * A map reference whose document is gone follows the same rules as a list or a set reference: the entry is left out when
 * {@code ignoreMissing} is set, and a {@link ReferenceException} is thrown when it is not.
 *
 * @see <a href="https://github.com/MorphiaOrg/morphia/issues/4841">#4841</a>
 */
@Tag("references")
public class MapReferenceMissingValueTest extends ProxyTestBase {
    private static final long HOLDER_ID = 1;

    @Test
    public void eagerIgnoresMissing() {
        saveAndDelete(new IgnoringHolder());

        IgnoringHolder loaded = load(IgnoringHolder.class, HOLDER_ID);

        assertRemaining(loaded.values);
    }

    @Test
    public void lazyIgnoresMissing() {
        checkForProxyTypes();

        saveAndDelete(new LazyIgnoringHolder());

        LazyIgnoringHolder loaded = load(LazyIgnoringHolder.class, HOLDER_ID);

        assertIsProxy(loaded.values);
        assertNotFetched(loaded.values);
        assertRemaining(loaded.values);
        assertFetched(loaded.values);
    }

    @Test
    public void eagerThrowsForMissing() {
        saveAndDelete(new StrictHolder());

        Assertions.assertThrows(ReferenceException.class, () -> load(StrictHolder.class, HOLDER_ID));
    }

    @Test
    public void lazyThrowsForMissing() {
        checkForProxyTypes();

        saveAndDelete(new LazyStrictHolder());

        LazyStrictHolder loaded = load(LazyStrictHolder.class, HOLDER_ID);

        assertIsProxy(loaded.values);
        // size() answers from the ids of the proxy, so it does not load.
        Assertions.assertThrows(ReferenceException.class, () -> loaded.values.get("key1"));
    }

    @Test
    public void oneEntityUnderSeveralKeys() {
        getMapper().map(Value.class, IgnoringHolder.class);

        Value shared = new Value();
        shared.id = 42;
        IgnoringHolder holder = new IgnoringHolder();
        holder.id = HOLDER_ID;
        holder.values.put("first", shared);
        holder.values.put("second", shared);
        getDs().save(List.of(shared, holder));

        IgnoringHolder loaded = load(IgnoringHolder.class, HOLDER_ID);

        Assertions.assertEquals(List.of("first", "second"), new ArrayList<>(loaded.values.keySet()));
        Assertions.assertEquals(42, loaded.values.get("first").id);
        Assertions.assertEquals(42, loaded.values.get("second").id);
    }

    @Test
    public void listValuesLoad() {
        saveListHolder(new ListValuedHolder());

        ListValuedHolder loaded = load(ListValuedHolder.class, HOLDER_ID);

        Assertions.assertEquals(List.of("first", "second"), new ArrayList<>(loaded.values.keySet()));
        Assertions.assertEquals(List.of(1L, 2L), ids(loaded.values.get("first")));
        Assertions.assertEquals(List.of(3L), ids(loaded.values.get("second")));
    }

    @Test
    public void listValuesIgnoreMissing() {
        saveListHolder(new ListValuedHolder());
        getDs().find(Value.class).filter(eq("_id", 2)).delete();

        ListValuedHolder loaded = load(ListValuedHolder.class, HOLDER_ID);

        Assertions.assertEquals(List.of(1L), ids(loaded.values.get("first")));
        Assertions.assertEquals(List.of(3L), ids(loaded.values.get("second")));
    }

    @Test
    public void listValuesThrowForMissing() {
        saveListHolder(new StrictListValuedHolder());
        getDs().find(Value.class).filter(eq("_id", 2)).delete();

        Assertions.assertThrows(ReferenceException.class, () -> load(StrictListValuedHolder.class, HOLDER_ID));
    }

    /**
     * Saves a holder mapping "first" to values 1 and 2 and "second" to value 3.
     */
    private void saveListHolder(ListValued holder) {
        getMapper().map(Value.class, holder.getClass());
        List<Value> values = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            Value value = new Value();
            value.id = i;
            values.add(value);
        }
        getDs().save(values);
        holder.id(HOLDER_ID);
        holder.values().put("first", List.of(values.get(0), values.get(1)));
        holder.values().put("second", List.of(values.get(2)));
        getDs().save(holder);
    }

    private static List<Long> ids(List<Value> values) {
        return values.stream().map(v -> v.id).toList();
    }

    /**
     * Saves a holder with three values in key order and deletes the document the middle key points at.
     */
    private <T extends Holder> void saveAndDelete(T holder) {
        getMapper().map(Value.class, holder.getClass());

        holder.id(HOLDER_ID);
        for (int i = 1; i <= 3; i++) {
            Value value = new Value();
            value.id = i;
            holder.values().put("key" + i, value);
            getDs().save(value);
        }
        getDs().save(holder);

        getDs().find(Value.class).filter(eq("_id", 2)).delete();
        Assertions.assertEquals(2, getDs().find(Value.class).count());
    }

    private <T> T load(Class<T> type, long id) {
        T loaded = getDs().find(type).filter(eq("_id", id)).first();
        Assertions.assertNotNull(loaded);
        return loaded;
    }

    private void assertRemaining(Map<String, Value> values) {
        Assertions.assertEquals(List.of("key1", "key3"), new ArrayList<>(values.keySet()));
        Assertions.assertEquals(1, values.get("key1").id);
        Assertions.assertEquals(3, values.get("key3").id);
    }

    private interface Holder {
        void id(long id);

        Map<String, Value> values();
    }

    @Entity
    private static class Value {
        @Id
        private long id;
    }

    @Entity
    private static class IgnoringHolder implements Holder {
        @Id
        private long id;
        @Reference(ignoreMissing = true)
        private Map<String, Value> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, Value> values() {
            return values;
        }
    }

    @Entity
    private static class LazyIgnoringHolder implements Holder {
        @Id
        private long id;
        @Reference(lazy = true, ignoreMissing = true)
        private Map<String, Value> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, Value> values() {
            return values;
        }
    }

    @Entity
    private static class StrictHolder implements Holder {
        @Id
        private long id;
        @Reference
        private Map<String, Value> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, Value> values() {
            return values;
        }
    }

    @Entity
    private static class LazyStrictHolder implements Holder {
        @Id
        private long id;
        @Reference(lazy = true)
        private Map<String, Value> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, Value> values() {
            return values;
        }
    }

    private interface ListValued {
        void id(long id);

        Map<String, List<Value>> values();
    }

    @Entity
    private static class ListValuedHolder implements ListValued {
        @Id
        private long id;
        @Reference(ignoreMissing = true)
        private Map<String, List<Value>> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, List<Value>> values() {
            return values;
        }
    }

    @Entity
    private static class StrictListValuedHolder implements ListValued {
        @Id
        private long id;
        @Reference
        private Map<String, List<Value>> values = new LinkedHashMap<>();

        @Override
        public void id(long id) {
            this.id = id;
        }

        @Override
        public Map<String, List<Value>> values() {
            return values;
        }
    }
}

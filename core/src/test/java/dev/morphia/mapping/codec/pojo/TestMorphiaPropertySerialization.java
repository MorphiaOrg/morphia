package dev.morphia.mapping.codec.pojo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.morphia.config.MorphiaConfig;
import dev.morphia.mapping.codec.MorphiaPropertySerialization;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestMorphiaPropertySerialization {
    @Test
    public void skipsEmptiesWhicheverValuesCameBefore() {
        MorphiaPropertySerialization serialization = serialization(MorphiaConfig.load());

        // a plain value first, so its class is remembered as neither a Map nor a Collection
        assertTrue(serialization.shouldSerialize("value"));
        assertTrue(serialization.shouldSerialize("value"));
        assertFalse(serialization.shouldSerialize(new ArrayList<>()));
        assertTrue(serialization.shouldSerialize(new ArrayList<>(List.of("x"))));
        assertFalse(serialization.shouldSerialize(new HashMap<>()));
        assertTrue(serialization.shouldSerialize(new HashMap<>(Map.of("k", "v"))));
        assertTrue(serialization.shouldSerialize(42));
        assertTrue(serialization.shouldSerialize("value"));
        assertFalse(serialization.shouldSerialize(new ArrayList<>()));
        assertFalse(serialization.shouldSerialize(null));
    }

    @Test
    public void neverRemembersAContainerClassAsPlain() {
        MorphiaPropertySerialization serialization = serialization(MorphiaConfig.load());

        assertFalse(serialization.shouldSerialize(new ArrayList<>()));
        assertTrue(serialization.shouldSerialize(new ArrayList<>(List.of("x"))));
        assertFalse(serialization.shouldSerialize(new ArrayList<>()));
        assertTrue(serialization.shouldSerialize(new HashMap<>(Map.of("k", "v"))));
        assertFalse(serialization.shouldSerialize(new HashMap<>()));
    }

    @Test
    public void storesEmptiesAndNullsWhenConfigured() {
        MorphiaPropertySerialization serialization = serialization(MorphiaConfig.load().storeEmpties(true).storeNulls(true));

        assertTrue(serialization.shouldSerialize("value"));
        assertTrue(serialization.shouldSerialize(new ArrayList<>()));
        assertTrue(serialization.shouldSerialize(new HashMap<>()));
        assertTrue(serialization.shouldSerialize(null));
    }

    private static MorphiaPropertySerialization serialization(MorphiaConfig config) {
        return new MorphiaPropertySerialization(config, new PropertyModelBuilder(null));
    }
}

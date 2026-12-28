package dev.morphia.test.mapping.codec.harness.models;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;

import org.bson.BsonUndefined;
import org.bson.types.MaxKey;
import org.bson.types.MinKey;
import org.bson.types.ObjectId;

@Entity("harness_terminal_values")
public class HarnessTerminalValues {
    @Id
    private ObjectId id;
    private MinKey minKey;
    private MaxKey maxKey;
    private BsonUndefined undefined;
    private Object minKeyAsObject;
    private Object maxKeyAsObject;
    private Object undefinedAsObject;

    public HarnessTerminalValues() {
    }

    public static HarnessTerminalValues sample() {
        HarnessTerminalValues entity = new HarnessTerminalValues();
        entity.id = new ObjectId("65000000000000000000000e");
        entity.minKey = new MinKey();
        entity.maxKey = new MaxKey();
        entity.undefined = new BsonUndefined();
        entity.minKeyAsObject = new MinKey();
        entity.maxKeyAsObject = new MaxKey();
        entity.undefinedAsObject = new BsonUndefined();
        return entity;
    }

    public ObjectId getId() {
        return id;
    }
}

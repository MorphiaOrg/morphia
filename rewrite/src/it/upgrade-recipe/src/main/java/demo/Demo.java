package demo;

import dev.morphia.Datastore;
import dev.morphia.aggregation.stages.Limit;

public class Demo {
    public Object stage() {
        return Limit.of(10);
    }

    public Object first(Datastore ds) {
        return ds.find("other", Object.class).first();
    }
}

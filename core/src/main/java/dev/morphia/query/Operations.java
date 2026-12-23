package dev.morphia.query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.StringJoiner;

import dev.morphia.Datastore;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.PathTarget;
import dev.morphia.mapping.codec.pojo.EntityModel;
import dev.morphia.mapping.codec.pojo.PropertyModel;
import dev.morphia.query.filters.Filter;

import org.bson.Document;

/**
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public class Operations {
    private final Map<String, List<OperationTarget>> ops = new HashMap<>();
    private final Datastore datastore;
    private final EntityModel entityModel;

    public Operations(Datastore datastore, EntityModel model) {
        this.datastore = datastore;
        this.entityModel = model;
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", Operations.class.getSimpleName() + "[", "]")
                .add("ops=" + ops)
                .toString();
    }

    protected void versionUpdate() {
        PropertyModel versionField = entityModel.getVersionProperty();
        if (versionField != null) {
            List<OperationTarget> operationTargets = ops.get("$inc");
            String version = versionField.getMappedName();
            boolean already = operationTargets != null
                    && operationTargets.stream()
                            .anyMatch(tv -> {
                                PathTarget target = tv.getTarget();
                                return target != null && target.translatedPath().equals(version);
                            });
            if (!already) {
                add("$inc", new OperationTarget(new PathTarget(datastore.getMapper(), entityModel, versionField.getName()), 1L));
            }
        }
    }

    /**
     * Add an operator
     *
     * @param operator the operator
     * @param value    the value
     */
    public void add(String operator, OperationTarget value) {
        ops.computeIfAbsent(operator, o -> new ArrayList<>()).add(value);
    }

    /**
     * @return the Document form of this instance
     */
    public Document toDocument() {
        versionUpdate();

        Document document = new Document();
        Document literals = new Document();
        for (Entry<String, List<OperationTarget>> entry : ops.entrySet()) {
            Document targets = new Document();
            for (OperationTarget operationTarget : entry.getValue()) {
                Object encode = operationTarget.encode(datastore);
                if (entry.getKey().equals("$pull") && !(operationTarget.getValue() instanceof Filter)
                        && !(operationTarget instanceof PullCondition)) {
                    pullLiterals((Document) encode, targets, literals);
                } else if (encode instanceof Document) {
                    targets.putAll((Document) encode);
                } else {
                    document.put(entry.getKey(), encode);
                }
            }
            if (!targets.isEmpty()) {
                document.put(entry.getKey(), targets);
            }
        }
        if (!literals.isEmpty()) {
            Document pullAll = (Document) document.computeIfAbsent("$pullAll", k -> new Document());
            literals.forEach((path, values) -> {
                List<Object> merged = new ArrayList<>((List<?>) pullAll.getOrDefault(path, List.of()));
                merged.addAll((List<?>) values);
                pullAll.put(path, merged);
            });
        }
        return document;
    }

    /**
     * A $pull value sent as a condition, as the deprecated {@code UpdateOperations.removeAll(String, Object)} has always done: #2828
     */
    static class PullCondition extends OperationTarget {
        PullCondition(PathTarget target, Object value) {
            super(target, value);
        }
    }

    /**
     * $pull runs a bare document as a condition, and its $eq looks inside nested arrays, so only $pullAll removes just the elements equal
     * to a document: #4900
     */
    @SuppressWarnings("unchecked")
    private static void pullLiterals(Document encoded, Document pulls, Document literals) {
        encoded.forEach((path, value) -> {
            if (value instanceof Document) {
                ((List<Object>) literals.computeIfAbsent(path, k -> new ArrayList<>())).add(value);
            } else {
                pulls.put(path, value);
            }
        });
    }

}

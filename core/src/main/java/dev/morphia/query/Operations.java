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
        Document literalPulls = new Document();
        for (Entry<String, List<OperationTarget>> entry : ops.entrySet()) {
            Document targets = new Document();
            for (OperationTarget operationTarget : entry.getValue()) {
                Object encode = operationTarget.encode(datastore);
                if (isLiteralPull(entry.getKey(), operationTarget, encode)) {
                    // $pull runs a bare document as a condition, and its $eq looks inside nested arrays, so only $pullAll removes just
                    // the elements equal to a document: #4900
                    ((Document) encode).forEach((path, value) -> pullAll(literalPulls, path, List.of(value)));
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
        if (!literalPulls.isEmpty()) {
            Document pullAll = (Document) document.computeIfAbsent("$pullAll", key -> new Document());
            literalPulls.forEach((path, values) -> pullAll(pullAll, path, (List<?>) values));
        }
        return document;
    }

    private static boolean isLiteralPull(String operator, OperationTarget target, Object encoded) {
        Object value = target.getValue();
        return operator.equals("$pull") && !(target instanceof ConditionTarget) && !(value instanceof Filter) && !(value instanceof Query)
                && encoded instanceof Document
                && ((Document) encoded).values().stream().allMatch(v -> v instanceof Document);
    }

    private static void pullAll(Document pullAll, String path, List<?> values) {
        // a pullAll on the same field removes its values too
        List<Object> merged = new ArrayList<>((List<?>) pullAll.getOrDefault(path, List.of()));
        merged.addAll(values);
        pullAll.put(path, merged);
    }

    /**
     * A $pull value sent as a condition, as the legacy removeAll does.
     */
    static class ConditionTarget extends OperationTarget {
        ConditionTarget(PathTarget target, Object value) {
            super(target, value);
        }
    }
}

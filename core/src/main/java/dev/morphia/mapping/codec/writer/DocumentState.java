package dev.morphia.mapping.codec.writer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Pattern;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.query.ValidationException;
import dev.morphia.sofia.Sofia;

import org.bson.BsonRegularExpression;
import org.bson.Document;

/**
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public class DocumentState extends ValueState<Map<String, Object>> {
    /**
     * Operators that can appear in an {@code $and} clause, so they may repeat in a set of query clauses
     */
    private static final Set<String> TOP_LEVEL = Set.of("$and", "$or", "$nor", "$expr", "$where", "$text", "$comment", "$jsonSchema");
    private final List<NameState> values = new ArrayList<>();
    private Document finished;

    DocumentState(DocumentWriter writer, WriteState previous) {
        super(writer, previous);
    }

    @Override
    public String toString() {
        StringJoiner joiner = new StringJoiner(", ", "{", finished != null ? "}" : "");
        values.forEach(v -> joiner.add(String.valueOf(v)));
        return joiner.toString();
    }

    @Override
    public Map<String, Object> value() {
        return finished;
    }

    @Override
    protected String state() {
        return "document";
    }

    @Override
    void end() {
        finished = new Document();
        if (isQueryClauses()) {
            Set<String> moved = new HashSet<>();
            Set<String> operators = new HashSet<>();
            String elementOperator = elementOperator();
            values.forEach(v -> {
                // a bare operator applies to each element of a plain-value array; $and can't hold one, so a repeat has no valid query
                if (elementOperator != null && v.name().startsWith("$") && !TOP_LEVEL.contains(v.name())
                        && !operators.add(v.name())) {
                    throw new ValidationException(Sofia.repeatedElementOperator(elementOperator, field(), v.name()));
                }
                mergeClause(finished, moved, v.name(), v.value());
            });
        } else {
            values.forEach(v -> merge(finished, v.name(), v.value()));
        }
        super.end();
    }

    @Override
    NameState name(String name) {
        NameState state = new NameState(getWriter(), name, this);
        values.add(state);
        return state;
    }

    /**
     * @return the operator that applies these clauses to the elements of an array, {@code $elemMatch} or {@code $pull}, or null if
     *         they apply to a whole document
     */
    @Nullable
    private String elementOperator() {
        if (!(previous() instanceof NameState name)) {
            return null;
        }
        if (name.name().equals("$elemMatch")) {
            return "$elemMatch";
        }
        // {$pull: {field: {clauses}}}
        return name.previous().previous() instanceof NameState operator && operator.name().equals("$pull") ? "$pull" : null;
    }

    /**
     * @return the field the enclosing {@code $elemMatch} or {@code $pull} applies to
     */
    private String field() {
        for (WriteState state = previous(); state != null; state = state.previous()) {
            if (state instanceof NameState name && !name.name().startsWith("$")) {
                return name.name();
            }
        }
        return "";
    }

    /**
     * @return true if this document holds query clauses: a query's root document, a value marked as a filter or an {@code $elemMatch}
     *         inside either
     */
    private boolean isQueryClauses() {
        WriteState previous = previous();
        return previous instanceof RootState && inFilter()
                || previous instanceof NameState name && (name.isFilter() || name.name().equals("$elemMatch") && inFilter());
    }

    /**
     * Adds a clause to a set of query clauses. A clause on a field that's already constrained folds into that field's operator
     * document when the two don't share an operator (a plain value becomes {@code $eq}); otherwise both clauses move to an
     * {@code $and} in this document, as do any later clauses on that field.
     *
     * @param target the clauses to update
     * @param moved  the keys whose clauses have moved to {@code $and}
     * @param key    the key to set
     * @param value  the value to add
     */
    static void mergeClause(Document target, Set<String> moved, String key, @Nullable Object value) {
        if (moved.contains(key)) {
            and(target, new Document(key, value));
        } else if (!target.containsKey(key)) {
            target.put(key, value);
        } else {
            Object current = target.get(key);
            if (key.equals("$and") && current instanceof List<?> clauses && value instanceof List<?> more) {
                List<Object> all = new ArrayList<>(clauses);
                all.addAll(more);
                target.put(key, all);
                return;
            }
            Object combined = key.startsWith("$") ? null : combine(current, value);
            if (combined != null) {
                target.put(key, combined);
            } else {
                target.remove(key);
                moved.add(key);
                and(target, new Document(key, current));
                and(target, new Document(key, value));
            }
        }
    }

    @Nullable
    private static Document combine(@Nullable Object current, @Nullable Object value) {
        boolean currentOperators = isOperators(current);
        boolean valueOperators = isOperators(value);
        // {field: /re/} matches the pattern but {$eq: /re/} only a stored regex, so a pattern can't become $eq
        if (!currentOperators && !valueOperators || isRegex(current) || isRegex(value)) {
            return null;
        }
        Document combined = currentOperators ? new Document((Document) current) : new Document("$eq", current);
        Document added = valueOperators ? (Document) value : new Document("$eq", value);
        if (!Collections.disjoint(combined.keySet(), added.keySet())) {
            return null;
        }
        combined.putAll(added);
        return combined;
    }

    private static boolean isOperators(@Nullable Object value) {
        return value instanceof Document document && !document.isEmpty()
                && document.keySet().stream().allMatch(k -> k.startsWith("$"));
    }

    private static boolean isRegex(@Nullable Object value) {
        return value instanceof BsonRegularExpression || value instanceof Pattern;
    }

    private static void and(Document target, Document clause) {
        List<Object> clauses = target.get("$and") instanceof List<?> existing ? new ArrayList<>(existing) : new ArrayList<>();
        clauses.add(clause);
        target.put("$and", clauses);
    }

    /**
     * Adds a value to a document combining it with any existing value for the same key rather than replacing it. Operators (keys starting
     * with {@code $}) are combined using {@code $and} while subdocuments are merged recursively. Existing subdocuments are copied rather
     * than modified in place.
     *
     * @param target the document to update
     * @param key    the key to set
     * @param value  the value to add
     */
    static void merge(Document target, String key, @Nullable Object value) {
        if (target.containsKey(key)) {
            Object current = target.get(key);
            if (key.startsWith("$")) {
                target.remove(key);
                merge(target, "$and", List.of(new Document(key, current), new Document(key, value)));
                return;
            } else if (current instanceof Document && value instanceof Document) {
                Document merged = new Document((Document) current);
                ((Document) value).forEach((k, v) -> merge(merged, k, v));
                target.put(key, merged);
                return;
            }
        }
        target.put(key, value);
    }
}

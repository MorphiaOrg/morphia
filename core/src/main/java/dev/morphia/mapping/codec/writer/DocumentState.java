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

import org.bson.BsonRegularExpression;
import org.bson.Document;

import static java.lang.String.format;
import static java.util.List.of;

/**
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public class DocumentState extends ValueState<Map<String, Object>> {
    private static final Set<String> LOGICAL = Set.of("$and", "$or", "$nor");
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

    @SuppressWarnings("unchecked")
    private Document andTogether(Document doc, String key, @Nullable Object additional) {
        if (additional != null) {
            Document newSubdoc = new Document(key, additional);
            var extant = doc.remove(key);
            List<Document> and = (List<Document>) doc.get("$and");
            if (and != null) {
                and.add(newSubdoc);
            } else {
                and = new ArrayList<>();
                and.addAll(of(new Document(key, extant), newSubdoc));
                doc.put("$and", and);
                return newSubdoc;
            }
        }
        return doc;
    }

    @Override
    void end() {
        finished = new MergingDocument(holdsClauses());
        values.forEach(v -> {
            finished.put(v.name(), v.value());
        });
        finished = new Document(finished);
        super.end();
    }

    /**
     * @return true if this document holds filter clauses, whose clauses on one field are combined rather than replaced: #4914. Those
     *         are a query's own document, the filters of a {@code $match}, {@code $geoNear}'s {@code query} or {@code $graphLookup}'s
     *         {@code restrictSearchWithMatch}, an {@code $elemMatch}, and each clause of an {@code $and}, {@code $or} or {@code $nor}
     *         in one of those. Values, such as a literal document compared with {@code $eq}, and expressions keep the last value.
     */
    boolean holdsClauses() {
        WriteState parent = previous();
        if (parent instanceof RootState) {
            return getWriter().isQuery();
        }
        if (parent instanceof NameState) {
            String name = ((NameState) parent).name();
            String stage = stageName(parent);
            return name.equals("$match") || name.equals("$elemMatch") || name.equals("query") && "$geoNear".equals(stage)
                    || name.equals("restrictSearchWithMatch") && "$graphLookup".equals(stage);
        }
        if (parent instanceof ArrayState && parent.previous() instanceof NameState) {
            NameState logical = (NameState) parent.previous();
            return LOGICAL.contains(logical.name()) && logical.previous() instanceof DocumentState
                    && ((DocumentState) logical.previous()).holdsClauses();
        }
        return false;
    }

    /**
     * @return the name of the document holding this name's document, such as {@code $geoNear} for its {@code query}
     */
    @Nullable
    private static String stageName(WriteState name) {
        WriteState document = name.previous();
        WriteState stage = document != null ? document.previous() : null;
        return stage instanceof NameState ? ((NameState) stage).name() : null;
    }

    @Override
    NameState name(String name) {
        NameState state = new NameState(getWriter(), name, this);
        values.add(state);
        return state;
    }

    /**
     * @morphia.internal
     * @hidden
     */
    @MorphiaInternal
    public static class MergingDocument extends Document {
        /**
         * Query operators other than {@code $and} and {@code $or} that apply to a whole document, so a repeat moves to an {@code $and}
         */
        private static final Set<String> CLAUSES = Set.of("$nor", "$expr", "$where", "$text", "$comment", "$jsonSchema",
                "$sampleRate");
        private final Set<String> moved = new HashSet<>();
        private final boolean query;

        public MergingDocument() {
            query = false;
        }

        public MergingDocument(String key, Object value) {
            super(key, value);
            query = false;
        }

        /**
         * @param query true if this document holds a query's clauses, whose repeats on a field are combined rather than replaced
         */
        MergingDocument(boolean query) {
            this.query = query;
        }

        @Override
        @SuppressWarnings({ "rawtypes", "unchecked" })
        public Object put(String key, Object value) {
            if (query && (!key.startsWith("$") || CLAUSES.contains(key)) && (containsKey(key) || moved.contains(key))) {
                putClause(key, value);
                return null;
            }
            if (query && (key.equals("$and") || key.equals("$or")) && containsKey(key)) {
                // each side keeps its own clauses, whatever Iterable a seed passed to find() holds them in
                var current = get(key);
                var list = List.of(new MergingDocument(key, clauses(key, current)), new MergingDocument(key, clauses(key, value)));
                remove(key);
                put("$and", list);
                return current;
            }
            if (containsKey(key)) {
                var current = get(key);
                if (current instanceof Document && value instanceof Document) {
                    return super.put(key, merge((Document) current, (Document) value));
                } else if ((key.equals("$and") || key.equals("$or")) && current instanceof List && value instanceof List) {
                    var list = List.of(new MergingDocument(key, current), new MergingDocument(key, value));
                    remove(key);
                    put("$and", list);
                    return current;
                }
            }
            return super.put(key, value);
        }

        /**
         * Adds a clause on a field, or a repeat of a whole-document operator such as {@code $nor}, that's already in this document. A
         * clause on a field folds into that field's operator document when the two don't share an
         * operator (a plain value becomes {@code $eq}); otherwise the new clause moves to an {@code $and}, as do any later clauses on
         * that field: #4914
         */
        @SuppressWarnings("unchecked")
        private void putClause(String key, @Nullable Object value) {
            if (!moved.contains(key)) {
                Object current = get(key);
                Document combined = key.startsWith("$") ? null : combine(current, value);
                if (combined != null) {
                    super.put(key, combined);
                    return;
                }
                // the first clause stays where it is, so a check for a top-level key, such as the discriminator, still finds it
                moved.add(key);
            }
            and(new Document(key, value));
        }

        // copies, so a seed query passed to find() isn't changed
        private static Document merge(Document current, Document value) {
            Document merged = new Document(current);
            merged.putAll(value);
            return merged;
        }

        @SuppressWarnings("unchecked")
        private void and(Document clause) {
            List<Object> clauses = containsKey("$and") ? clauses("$and", get("$and")) : new ArrayList<>();
            clauses.add(clause);
            super.put("$and", clauses);
        }

        /**
         * @return a copy of a logical operator's clauses, which a seed passed to find() can hold in any Iterable, such as a Set
         * @throws ValidationException if the value can't hold clauses, rather than replacing them
         */
        @SuppressWarnings("unchecked")
        private static List<Object> clauses(String key, @Nullable Object value) {
            if (!(value instanceof Iterable)) {
                throw new ValidationException(format("%s holds clauses in an array, not %s", key, value));
            }
            List<Object> clauses = new ArrayList<>();
            ((Iterable<Object>) value).forEach(clauses::add);
            return clauses;
        }

        @Nullable
        @SuppressWarnings("unchecked")
        private static Document combine(@Nullable Object current, @Nullable Object value) {
            boolean currentOperators = isOperators(current);
            boolean valueOperators = isOperators(value);
            // {field: /re/} matches the pattern but {$eq: /re/} only a stored regex, so a pattern can't become $eq
            if (!currentOperators && !valueOperators || isRegex(current) || isRegex(value)) {
                return null;
            }
            Document combined = currentOperators ? new Document((Map<String, Object>) current) : new Document("$eq", current);
            Document added = valueOperators ? new Document((Map<String, Object>) value) : new Document("$eq", value);
            if (!Collections.disjoint(combined.keySet(), added.keySet())) {
                return null;
            }
            combined.putAll(added);
            return combined;
        }

        // a seed passed to find() can hold its operators in any Map, such as a BsonDocument
        private static boolean isOperators(@Nullable Object value) {
            // a DBRef's keys start with $ too, but it's a value
            return value instanceof Map && !((Map<?, ?>) value).isEmpty() && !((Map<?, ?>) value).containsKey("$ref")
                    && ((Map<?, ?>) value).keySet().stream().allMatch(k -> k instanceof String && ((String) k).startsWith("$"));
        }

        private static boolean isRegex(@Nullable Object value) {
            return value instanceof BsonRegularExpression || value instanceof Pattern;
        }

        @Override
        public void putAll(Map<? extends String, ?> map) {
            map.entrySet().forEach(entry -> put(entry.getKey(), entry.getValue()));
            super.putAll(map);
        }
    }
}

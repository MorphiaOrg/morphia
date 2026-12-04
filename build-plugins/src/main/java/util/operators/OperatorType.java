package util.operators;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The four kinds of operator the docs' reference tables cover, each marked in core's javadoc by its own tag.
 */
public enum OperatorType {
    /** Aggregation expressions, accumulators and window functions. */
    EXPRESSIONS("aggregation.expression", "aggregation/expressions",
            Map.of("AGGREGATION_EXPRESSION", "expression", "GROUP_ACCUMULATOR", "accumulator", "WINDOW_FUNCTION", "window")),
    /** Aggregation pipeline stages. */
    STAGES("aggregation.stage", "aggregation/stages", Map.of("PIPELINE_STAGE", "stage")),
    /** Query filters. */
    FILTERS("query.filter", "query/filters", Map.of("QUERY_PREDICATE", "filter")),
    /** Update operators. */
    UPDATES("update.operator", "query/updates", Map.of("UPDATE_OPERATOR", "update"));

    private final String tag;
    private final String testPackage;
    private final Map<String, String> contexts;

    OperatorType(String tag, String testPackage, Map<String, String> contexts) {
        this.tag = tag;
        this.testPackage = testPackage;
        this.contexts = contexts;
    }

    /**
     * @return the javadoc tag, without its leading {@code @}
     */
    public String tag() {
        return tag;
    }

    /**
     * @return the key this type's operators are listed under in the data file
     */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the path, under {@code dev/morphia/test}, of this type's operator tests
     */
    public String testPackage() {
        return testPackage;
    }

    /**
     * @return the scenario plan contexts that belong to this type
     */
    public Set<String> contexts() {
        return contexts.keySet();
    }

    /**
     * @param context a scenario plan context
     * @return the short label the docs show for it
     */
    public String contextLabel(String context) {
        return contexts.get(context);
    }

    /**
     * @param tag a javadoc tag name, with or without its leading {@code @}
     * @return the type it marks, or null
     */
    public static OperatorType forTag(String tag) {
        String name = tag.startsWith("@") ? tag.substring(1) : tag;
        for (OperatorType type : values()) {
            if (type.tag.equals(name)) {
                return type;
            }
        }
        return null;
    }
}

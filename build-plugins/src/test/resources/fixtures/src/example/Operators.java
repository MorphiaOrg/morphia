package example;

import java.util.List;
import java.util.Map;

import static example.Keyword.*;

/**
 * Operators.
 *
 * @update.operator $
 * @update.operator $[&lt;identifier&gt;]
 * @aggregation.stage $group
 */
public class Operators {
    /**
     * @aggregation.expression $$ROOT
     */
    public static final String ROOT = "$$ROOT";

    /**
     * @aggregation.expression $$NOW
     */
    static final String NOW = "$$NOW";

    /**
     * @param field  the field
     * @param values the values
     * @return the operator
     * @update.operator $addToSet
     * @update.operator $each
     */
    public static Object addToSet(String field, List<?> values) {
        return null;
    }

    /**
     * @param filters the filters
     * @return the filter
     * @query.filter $and
     */
    public static Object and(Filter... filters) {
        return null;
    }

    /**
     * @param grid   a grid
     * @param counts the counts
     * @return the expression
     * @aggregation.expression $arrays
     */
    public static Object arrays(String[][] grid, int[] counts) {
        return null;
    }

    /**
     * @param value a value
     * @param map   a map
     * @param list  a list
     * @param <T>   the type
     * @return the expression
     * @aggregation.expression $generic
     */
    public static <T extends Number> Object generic(T value, Map<String, T> map, List<? extends T> list) {
        return null;
    }

    /**
     * @param keyword a keyword, named through a static on-demand import of its own members
     * @return the expression
     * @aggregation.expression $keyword
     */
    public static Object keyword(Keyword keyword) {
        return TEXT_SCORE;
    }

    /**
     * @param inner  a member type
     * @param deeper a member type's member type
     * @return the expression
     * @aggregation.expression $nested
     */
    public static Object nested(Inner inner, Inner.Deeper deeper) {
        return null;
    }

    /**
     * @return the stage
     * @aggregation.stage $group
     */
    public static Object group() {
        return null;
    }

    /**
     * @return the expression
     * @aggregation.expression $hidden
     * @hidden
     */
    public static Object hidden() {
        return null;
    }

    /**
     * @return the expression
     * @aggregation.expression $internal
     * @morphia.internal
     */
    public static Object internal() {
        return null;
    }

    /**
     * @return the expression
     * @aggregation.expression $annotated
     */
    @MorphiaInternal
    public static Object annotated() {
        return null;
    }

    /**
     * @return the expression
     * @aggregation.expression $packagePrivate
     */
    static Object packagePrivate() {
        return null;
    }

    /**
     * A member type.
     */
    public static class Inner {
        /**
         * @param deeper a member type of this type
         * @return the expression
         * @aggregation.expression $innerOp
         */
        public Object op(Deeper deeper) {
            return null;
        }

        /**
         * A member type's member type.
         */
        public static class Deeper {
        }
    }

    private static class Hidden {
        /**
         * @return the expression
         * @aggregation.expression $privateNested
         */
        public Object op() {
            return null;
        }
    }
}

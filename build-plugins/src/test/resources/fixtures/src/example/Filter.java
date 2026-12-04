package example;

/**
 * A filter.
 */
public interface Filter {
    /**
     * @return the negated filter
     * @query.filter $not
     */
    Filter not();
}

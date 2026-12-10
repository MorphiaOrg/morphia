package util.operators;

/**
 * A public API element tagged with an operator: a method, a field, or a type.
 *
 * @param label   what the docs show, e.g. {@code Filters#gt(String,Object)}
 * @param javadoc the element's javadoc page and anchor, relative to the javadoc root
 */
public record Member(String label, String javadoc) implements Comparable<Member> {
    @Override
    public int compareTo(Member other) {
        int result = label.compareTo(other.label);
        return result != 0 ? result : javadoc.compareTo(other.javadoc);
    }
}

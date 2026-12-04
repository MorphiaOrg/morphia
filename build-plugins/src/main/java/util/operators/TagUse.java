package util.operators;

/**
 * One operator tag on one element.
 *
 * @param type     the operator type the tag marks
 * @param operator the operator, unescaped, e.g. {@code $gt}
 * @param member   the tagged element
 * @param typeTag  true when the tag is on a type rather than a method or field
 */
public record TagUse(OperatorType type, String operator, Member member, boolean typeTag) {
}

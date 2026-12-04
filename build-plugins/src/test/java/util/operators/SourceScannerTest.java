package util.operators;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SourceScannerTest {
    private final SourceScanner scanner = new SourceScanner();
    private List<TagUse> uses;

    @BeforeAll
    void scan() throws Exception {
        uses = scanner.scan(fixtures());
    }

    static Path fixtures() throws URISyntaxException {
        return Path.of(SourceScannerTest.class.getResource("/fixtures/src").toURI());
    }

    private Map<String, TagUse> byLabel(String operator) {
        return uses.stream()
                .filter(use -> use.operator().equals(operator))
                .collect(Collectors.toMap(use -> use.member().label(), use -> use));
    }

    private String anchor(String operator) {
        List<TagUse> matches = uses.stream().filter(use -> use.operator().equals(operator)).toList();
        assertEquals(1, matches.size(), () -> operator + ": " + matches);
        return matches.get(0).member().javadoc();
    }

    @Test
    void everyTagOnAMethod() {
        assertEquals("example/Operators.html#addToSet(java.lang.String,java.util.List)", anchor("$addToSet"));
        assertEquals("example/Operators.html#addToSet(java.lang.String,java.util.List)", anchor("$each"));
    }

    @Test
    void typeAndFieldTags() {
        TagUse positional = byLabel("$").get("Operators");
        assertTrue(positional.typeTag());
        assertEquals(OperatorType.UPDATES, positional.type());
        assertEquals("example/Operators.html", positional.member().javadoc());

        assertEquals("example/Operators.html#ROOT", anchor("$$ROOT"));
        assertEquals("example/Keyword.html#SEARCH_META", anchor("$$SEARCH_META"));
        assertEquals(Set.of("Operators", "Operators#group()"), byLabel("$group").keySet());
    }

    @Test
    void escapedTags() {
        assertEquals("example/Operators.html", anchor("$[<identifier>]"));
    }

    @Test
    void anchors() {
        assertEquals("example/Operators.html#and(example.Filter...)", anchor("$and"));
        assertEquals("example/Operators.html#arrays(java.lang.String[][],int[])", anchor("$arrays"));
        assertEquals("example/Operators.html#generic(java.lang.Number,java.util.Map,java.util.List)", anchor("$generic"));
        assertEquals("example/Operators.html#keyword(example.Keyword)", anchor("$keyword"));
        assertEquals("example/Operators.html#nested(example.Operators.Inner,example.Operators.Inner.Deeper)", anchor("$nested"));
        assertEquals("example/Operators.Inner.html#op(example.Operators.Inner.Deeper)", anchor("$innerOp"));
        assertEquals("example/Filter.html#not()", anchor("$not"));
    }

    @Test
    void labels() {
        assertEquals(Set.of("Operators#arrays(String[][],int[])"), byLabel("$arrays").keySet());
        assertEquals(Set.of("Operators#generic(Number,Map,List)"), byLabel("$generic").keySet());
        assertEquals(Set.of("Operators#nested(Inner,Inner.Deeper)"), byLabel("$nested").keySet());
        assertEquals(Set.of("Operators.Inner#op(Deeper)"), byLabel("$innerOp").keySet());
        assertEquals(Set.of("Operators#and(Filter...)"), byLabel("$and").keySet());
    }

    @Test
    void internalAndNonPublicElementsAreSkipped() {
        for (String operator : List.of("$hidden", "$internal", "$annotated", "$packagePrivate", "$privateNested", "$$NOW")) {
            assertFalse(uses.stream().anyMatch(use -> use.operator().equals(operator)), operator);
        }
    }

    @Test
    void suspectTagsAreErrors() {
        assertEquals(List.of("example.Bad: @aggregation.expression 'Expressions' isn't an operator"), scanner.errors());
    }
}

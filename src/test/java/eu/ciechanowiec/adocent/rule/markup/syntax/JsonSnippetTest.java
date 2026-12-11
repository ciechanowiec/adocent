package eu.ciechanowiec.adocent.rule.markup.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * One RFC 8259 JSON text is accepted, and each near variant outside the grammar is rejected.
 *
 * <p>The verdicts agree with the ECMAScript JSON.parse oracle retained in
 * logs/code-syntax-2026-09-24/json-probe01 for every input inside the parser's resource limits.
 */
class JsonSnippetTest {

    private static final int LONG_NUMBER = 1200;

    private static final char BYTE_ORDER_MARK = 0xFEFF;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "{\"a\": 1, \"b\": [true, false, null]}", "42", "\"text\"", " \n\t{\"a\": 1}\n\n",
            "{\"a\": 1, \"a\": 2}", "[-0, 1e5, 1E+5, -1.5e-3, 0.0]", "\"\\ud800\"", "\"\\u00e9\\n\\/\"",
            "{\"miasto\": \"Łódź\"}", "{\"token\": \"eyJhbGciOi...\"}", "\"\\u0000\""
        }
    )
    void acceptsOneJsonText(String text) {
        assertTrue(new JsonSnippet(text).fault(Language.ENGLISH).isEmpty(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "{\"a\": 1,}", "[1, 2,]", "{\"a\": 1 // c\n}", "{\"a\": /* c */ 1}", "# c\n{\"a\": 1}", "{'a': 1}",
            "{a: 1}", "[NaN]", "[Infinity]", "[01]", "[+1]", "[.5]", "[1.]", "[0x10]", "[True]", "{\"a\": 1} x",
            "{\"a\": 1} {\"b\": 2}", "1 2", "", "  \n ", "{\"a\": 1, ...}", "[1, 2, ...]",
            "{\n  \"a\": 1\n  // other fields omitted\n}", "\"a\tb\"", "\"\\x41\"", "\"\\u00\"", "\"abc",
            "{\"a\": 1", "{\"a\" 1}", "[1 2]"
        }
    )
    void rejectsEveryTextOutsideTheGrammar(String text) {
        assertTrue(new JsonSnippet(text).fault(Language.ENGLISH).isPresent(), text);
    }

    @ParameterizedTest
    @ValueSource(ints = {501, 2000})
    void leavesNestingBeyondTheParserLimitUnassessed(int depth) {
        assertTrue(new JsonSnippet("[".repeat(depth) + "]".repeat(depth)).fault(Language.ENGLISH).isEmpty());
    }

    @Test
    void leavesANumberBeyondTheParserLimitUnassessed() {
        assertTrue(new JsonSnippet("[" + "1".repeat(LONG_NUMBER) + "]").fault(Language.ENGLISH).isEmpty());
    }

    @Test
    void placesAFaultAtItsContentLineAndColumn() {
        SyntaxFault fault = new JsonSnippet("{\n  \"a\": 1\n  // omitted\n}").fault(Language.ENGLISH).orElseThrow();
        assertEquals(2, fault.line());
        assertEquals("is not valid JSON at content line 3, column 3", fault.reason());
    }

    @Test
    void placesASecondValueWhereItStarts() {
        SyntaxFault fault = new JsonSnippet("{}\n\n[]").fault(Language.ENGLISH).orElseThrow();
        assertEquals(2, fault.line());
        assertEquals("holds a second JSON value after the first one at content line 3, column 1", fault.reason());
    }

    @Test
    void rejectsALeadingByteOrderMark() {
        assertTrue(new JsonSnippet(BYTE_ORDER_MARK + "{\"a\": 1}").fault(Language.ENGLISH).isPresent());
    }

    @Test
    void namesEmptyContent() {
        assertEquals("holds no JSON value", new JsonSnippet(" ").fault(Language.ENGLISH).orElseThrow().reason());
    }

    @Test
    void namesTheFaultInTheLanguageOfTheCheckedText() {
        SyntaxFault fault = new JsonSnippet("{}\n\n[]").fault(Language.POLISH).orElseThrow();
        assertEquals("zawiera drugą wartość JSON po pierwszej (wiersz treści 3, kolumna 1)", fault.reason());
    }
}

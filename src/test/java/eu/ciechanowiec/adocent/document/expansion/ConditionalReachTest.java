package eu.ciechanowiec.adocent.document.expansion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Which lines a parse keeps past the conditionals of a document under the attributes set ahead of it.
 */
class ConditionalReachTest {

    private static final Path DOCUMENT = Path.of("book.adoc");

    private static final String TITLE = "= Book";

    private static final String KEPT = "Kept.";

    private static final String ENDIF = "endif::[]";

    private static final String IFDEF = "ifdef::x[]";

    private static final Map<String, String> SET = Map.of("x", "");

    @Test
    void keepsTheLinesOfAConditionalOnlyWhenItsAttributeIsSet() {
        DocumentSource source = source(TITLE, "", "Before.", IFDEF, KEPT, ENDIF, "After.");
        assertEquals(Set.of(1, 2, 3, 7), ConditionalReach.of(source, Map.of()).kept());
        assertEquals(Set.of(1, 2, 3, 5, 7), ConditionalReach.of(source, SET).kept());
    }

    @Test
    void keepsTheTextOfASingleLineConditionalOnlyWhenItsAttributeIsSet() {
        DocumentSource source = source(TITLE, "", "ifdef::x[Kept.]");
        assertFalse(ConditionalReach.of(source, Map.of()).reaches(3));
        assertTrue(ConditionalReach.of(source, SET).reaches(3));
    }

    @Test
    void decidesAConditionalByAnAttributeTheDocumentSetsBeforeIt() {
        DocumentSource source = source(TITLE, ":x:", "", IFDEF, KEPT, ENDIF);
        assertTrue(ConditionalReach.of(source, Map.of()).reaches(5));
    }

    @Test
    void keepsAnAttributeSetAheadOfTheDocumentWhereTheDocumentUnsetsIt() {
        DocumentSource source = source(TITLE, ":x!:", "", IFDEF, KEPT, ENDIF);
        assertFalse(ConditionalReach.of(source, Map.of()).reaches(5));
        assertTrue(ConditionalReach.of(source, SET).reaches(5));
    }

    @Test
    void comparesAnEvaluatedConditionalWithTheValueSetAheadOfTheDocument() {
        DocumentSource source = source(
            TITLE, ":audience: internal", "", "ifeval::[\"{audience}\" == \"internal\"]", KEPT, ENDIF
        );
        assertTrue(ConditionalReach.of(source, Map.of()).reaches(5));
        assertFalse(ConditionalReach.of(source, Map.of("audience", "external")).reaches(5));
    }

    @Test
    void leavesOutANestedConditionalWhoseOuterConditionalDoesNotHold() {
        DocumentSource source = source(TITLE, "", "ifndef::y[]", IFDEF, KEPT, ENDIF, ENDIF);
        assertTrue(ConditionalReach.of(source, SET).reaches(5));
        assertFalse(ConditionalReach.of(source, Map.of("x", "", "y", "")).reaches(5));
    }

    @Test
    void findsALineOfAnIncludedFileByWhereItWasWritten() {
        Path included = Path.of("terms.adoc");
        DocumentSource source = new DocumentSource(
            List.of(
                new SourceLine(DOCUMENT, 1, TITLE), new SourceLine(DOCUMENT, 2, ""),
                new SourceLine(DOCUMENT, 3, IFDEF), new SourceLine(included, 1, KEPT),
                new SourceLine(DOCUMENT, 5, ENDIF)
            )
        );
        SourceSpan written = new SourceSpan(included, 1, 1, 1, KEPT.length());
        assertFalse(ConditionalReach.of(source, Map.of()).reaches(written));
        assertTrue(ConditionalReach.of(source, SET).reaches(written));
    }

    private static DocumentSource source(String... lines) {
        return new DocumentSource(
            IntStream.range(0, lines.length)
                .mapToObj(index -> new SourceLine(DOCUMENT, index + 1, lines[index]))
                .toList()
        );
    }
}

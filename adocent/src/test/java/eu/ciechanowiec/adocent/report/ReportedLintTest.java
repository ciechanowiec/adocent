package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/*
 * The answer read here is the one the specification writes down, so what is proven is that a report
 * is drawn from the contract rather than from a shape this package invented for itself.
 */
class ReportedLintTest {

    private static final String SPECIFIED = """
        {
          "document": "README.adoc",
          "language": "en",
          "rules": 94,
          "words": 2140,
          "sentences": 132,
          "pages": 57,
          "findings": [
            {
              "path": "README.adoc",
              "rule": "Prose.Nonwords",
              "message": "'irregardless' is not standard English, where 'regardless' is",
              "line": 64,
              "column": 5,
              "severity": "error"
            }
          ]
        }
        """;

    @Test
    void readsEveryFieldOfTheFindingTheSpecificationWritesDown() {
        ReportedFinding found = ReportedLint.of(SPECIFIED).findings().getFirst();
        assertEquals("README.adoc", found.path());
        assertEquals("Prose.Nonwords", found.rule());
        assertEquals(Severity.ERROR, found.severity());
        assertEquals("64:5", found.location());
        assertTrue(found.message().contains("not standard English"), found.message());
    }

    @Test
    void readsWhatTheRunReadAndRan() {
        assertEquals(
            "English · 94 applied rules · 2,140 words in 132 sentences · about 57 printed pages",
            ReportedLint.of(SPECIFIED).context().written()
        );
    }

    @Test
    void readsAnEmptyListOfFindingsAsNoFindingAtAll() {
        String empty = SPECIFIED.replaceAll("(?s)\"findings\": \\[.*]", "\"findings\": []");
        assertEquals(List.of(), ReportedLint.of(empty).findings());
    }

    @Test
    void weighsAnErrorAndNotAWarning() {
        ReportedFinding error = ReportedLint.of(SPECIFIED).findings().getFirst();
        ReportedFinding warning = ReportedLint.of(SPECIFIED.replace("\"error\"", "\"warning\""))
            .findings()
            .getFirst();
        assertTrue(error.weighs());
        assertEquals(Severity.WARNING, warning.severity());
        assertFalse(warning.weighs());
    }

    @Test
    void handsOutNoFindingListACallerCanChange() {
        List<ReportedFinding> handed = ReportedLint.of(SPECIFIED).findings();
        assertTrue(handed.getClass().getName().contains("Immutable"), handed.getClass().getName());
    }

    @Test
    void stopsTheRunWhenTheAnswerIsNoJsonAtAll() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> ReportedLint.of("Linting README.adoc")
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("cannot read"), diagnostic);
    }

    @Test
    void stopsTheRunWhenTheAnswerIsJsonOfAnotherShape() {
        FailedRunException failure = assertThrows(FailedRunException.class, () -> ReportedLint.of("[]"));
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("cannot read"), diagnostic);
    }

    @Test
    void stopsTheRunWhenTheFindingsAreNoArray() {
        String single = SPECIFIED.replaceAll("(?s)\"findings\": \\[(.*)]", "\"findings\": $1");
        FailedRunException failure = assertThrows(FailedRunException.class, () -> ReportedLint.of(single));
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("cannot read"), diagnostic);
    }

    @Test
    void stopsTheRunWhenAFindingIsMissingAField() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> ReportedLint.of(SPECIFIED.replace("\"rule\": \"Prose.Nonwords\",", ""))
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("rule"), diagnostic);
    }

    @Test
    void stopsTheRunWhenAFindingNamesASeverityAdocentNeverWrites() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> ReportedLint.of(SPECIFIED.replace("\"error\"", "\"disaster\""))
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("disaster"), diagnostic);
    }
}

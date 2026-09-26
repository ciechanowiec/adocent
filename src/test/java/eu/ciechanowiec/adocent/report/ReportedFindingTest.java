package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * The answer read here is the one the specification writes down, so what is proven is that a report
 * is drawn from the contract rather than from a shape this package invented for itself.
 */
class ReportedFindingTest {

    private static final String SPECIFIED = """
        [
          {
            "path": "README.adoc",
            "line": 64,
            "column": 5,
            "rule": "Prose.Nonwords",
            "severity": "error",
            "message": "'irregardless' is not standard English, where 'regardless' is"
          }
        ]
        """;

    @Test
    void readsEveryFieldOfTheFindingTheSpecificationWritesDown() {
        ReportedFinding found = ReportedFinding.listedIn(SPECIFIED).getFirst();
        assertEquals("README.adoc", found.path());
        assertEquals("Prose.Nonwords", found.rule());
        assertEquals(Severity.ERROR, found.severity());
        assertEquals("64:5", found.location());
        assertTrue(found.message().contains("not standard English"), found.message());
    }

    @Test
    void readsAnEmptyAnswerAsNoFindingAtAll() {
        assertEquals(List.of(), ReportedFinding.listedIn("[]"));
    }

    @Test
    void weighsAnErrorAndNotAWarning() {
        ReportedFinding error = ReportedFinding.listedIn(SPECIFIED).getFirst();
        ReportedFinding warning = ReportedFinding
            .listedIn(SPECIFIED.replace("\"error\"", "\"warning\""))
            .getFirst();
        assertTrue(error.weighs());
        assertEquals(Severity.WARNING, warning.severity());
        assertFalse(warning.weighs());
    }

    @Test
    void stopsTheRunWhenTheAnswerIsNoJsonAtAll() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> ReportedFinding.listedIn("Linting README.adoc")
        );
        String diagnostic = String.valueOf(failure.getMessage());
        assertTrue(diagnostic.contains("cannot read"), diagnostic);
    }

    @Test
    void stopsTheRunWhenTheAnswerIsJsonOfAnotherShape() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> ReportedFinding.listedIn("{\"path\": \"README.adoc\"}")
        );
        String diagnostic = String.valueOf(failure.getMessage());
        assertTrue(diagnostic.contains("cannot read"), diagnostic);
    }

    @Test
    void stopsTheRunWhenAFindingIsMissingAField() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> ReportedFinding.listedIn("[{\"path\": \"README.adoc\"}]")
        );
        String diagnostic = String.valueOf(failure.getMessage());
        assertTrue(diagnostic.contains("rule"), diagnostic);
    }

    @Test
    void stopsTheRunWhenAFindingNamesASeverityAdocentNeverWrites() {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> ReportedFinding.listedIn(SPECIFIED.replace("\"error\"", "\"disaster\""))
        );
        String diagnostic = String.valueOf(failure.getMessage());
        assertTrue(diagnostic.contains("disaster"), diagnostic);
    }
}

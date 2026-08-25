package eu.ciechanowiec.adocent.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * A finding with the rule that raised it named. The severity decides what the run ends with, and the
 * order decides what the output states first, so both are asked about here rather than through a run.
 */
class RaisedFindingTest {

    private static final Path PATH = Path.of("README.adoc");

    @Test
    void weighsOnTheRunWhenItIsAnError() {
        assertTrue(raised(1, Severity.ERROR).weighs());
    }

    @Test
    void weighsOnNoRunWhenItIsAWarning() {
        assertFalse(raised(1, Severity.WARNING).weighs());
    }

    @Test
    void statesWhereAndWhatTheRuleObjectedTo() {
        RaisedFinding first = raised(4, Severity.ERROR);
        assertEquals(PATH, first.path());
        assertEquals("Say it differently.", first.message());
    }

    @Test
    void ordersTheEarlierLineFirst() {
        RaisedFinding first = raised(2, Severity.ERROR);
        RaisedFinding second = raised(9, Severity.ERROR);
        assertEquals(List.of(first, second), Stream.of(second, first).sorted().toList());
    }

    private static RaisedFinding raised(int line, Severity severity) {
        return new RaisedFinding(
            RuleId.of("Project", "PartyNaming"),
            Finding.at(new SourceLine(PATH, line, "A sentence."), "Say it differently."),
            severity
        );
    }
}

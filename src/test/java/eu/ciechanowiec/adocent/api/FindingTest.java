package eu.ciechanowiec.adocent.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/*
 * What a rule may and may not raise. A finding is the one thing a custom rule builds by hand, so the
 * refusals here are what a rule author meets first.
 */
class FindingTest {

    private static final DocumentElement LINE = new SourceLine(Path.of("README.adoc"), 7, "A sentence.");

    @Test
    void placesAFindingWhereTheElementWasWritten() {
        Finding raised = Finding.at(LINE, "Say it differently.");
        assertEquals(LINE.span(), raised.span());
        assertEquals(Optional.empty(), raised.replacement());
    }

    @Test
    void carriesTheWordingThatWouldSatisfyTheRuleWhenTheRuleNamesOne() {
        Finding raised = Finding.at(LINE, "Say it differently.", "Another sentence.");
        assertEquals(Optional.of("Another sentence."), raised.replacement());
    }

    @Test
    void refusesAFindingThatSaysNothing() {
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> Finding.at(LINE, "   ")
        );
        String diagnostic = String.valueOf(refused.getMessage());
        assertTrue(diagnostic.contains("blank message"), diagnostic);
    }
}

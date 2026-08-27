package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The words a heading is judged by, over headings the fixtures of the two heading rules cannot write.
 *
 * <p>A fixture proves what a rule says about one document, and each of the two heading rules is
 * given four of them, so the words that establish nothing about the case of a heading are read here
 * rather than in a fifth fixture nobody may write.
 */
class HeadingCaseTest {

    @Test
    void leavesOutAnAcronymAndAWordCarryingACapitalInsideIt() {
        assertEquals(
            List.of("Reading", "the", "output", "of"),
            new HeadingCase("Reading the JSON output of macOS", List.of()).ordinary()
        );
    }

    @Test
    void leavesOutAWordTheStyleNamesAsAnException() {
        assertEquals(
            List.of("Running", "on"),
            new HeadingCase("Running Kubernetes on Azure", List.of("Kubernetes", "Azure")).ordinary()
        );
    }

    @Test
    void findsNoWordInAHeadingWrittenWithoutLetters() {
        assertEquals(List.of(), new HeadingCase("2.0.1", List.of()).ordinary());
    }

    @Test
    void readsWhetherAWordOpensWithACapital() {
        assertTrue(HeadingCase.capitalized("Cache"));
        assertFalse(HeadingCase.capitalized("cache"));
    }
}

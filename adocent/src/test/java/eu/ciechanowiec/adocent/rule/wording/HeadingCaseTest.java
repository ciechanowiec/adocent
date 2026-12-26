package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The words a heading is judged by, over headings the fixtures of the two heading rules cannot write.
 *
 * <p>A fixture proves what a rule says about one document, and each of the two heading rules is
 * given four of them, so the words that establish nothing about the case of a heading are read here
 * rather than in a fifth fixture nobody may write.
 *
 * <p>A name written wholly in lower case is one of those words, and it is the one the shape of a
 * word cannot reach, so both answers the vocabulary gives about it are read here too.
 */
class HeadingCaseTest {

    @Test
    void leavesOutAnAcronymAndAWordCarryingACapitalInsideIt() {
        assertEquals(
            List.of("Reading", "the", "output", "of"),
            new HeadingCase("Reading the JSON output of macOS", List.of(), none()).ordinary()
        );
    }

    @Test
    void leavesOutAWordTheStyleNamesAsAnException() {
        assertEquals(
            List.of("Running", "on"),
            new HeadingCase(
                "Running Kubernetes on Azure", List.of("Kubernetes", "Azure"), none()
            ).ordinary()
        );
    }

    @Test
    void findsNoWordInAHeadingWrittenWithoutLetters() {
        assertEquals(List.of(), new HeadingCase("2.0.1", List.of(), none()).ordinary());
    }

    @Test
    void leavesOutALowerCaseNameTheVocabularyFixesTheCaseOf() {
        assertEquals(
            List.of("Documenting", "with", "care"),
            new HeadingCase(
                "Documenting adocent with care", List.of(), new Vocabulary(Set.of("adocent"))
            ).ordinary()
        );
    }

    @Test
    void readsAWordTheVocabularyAcceptsInEitherCase() {
        assertEquals(
            List.of("Adding", "a", "servlet"),
            new HeadingCase(
                "Adding a servlet", List.of(), new Vocabulary(Set.of("servlet", "Servlet"))
            ).ordinary()
        );
    }

    @Test
    void readsWhetherAWordOpensWithACapital() {
        assertTrue(HeadingCase.capitalized("Cache"));
        assertFalse(HeadingCase.capitalized("cache"));
    }

    private static Vocabulary none() {
        return new Vocabulary(Set.of());
    }
}

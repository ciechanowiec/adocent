package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Punctuation standing at the mark that closes a phrase written in bold or italics. The marks of
 * italics are taken out before the engine reads, so a comma closing an italic phrase is followed by
 * the space after it. The mark of bold stays, and the rule about spacing after punctuation reads it as
 * the character following the comma and asks for a space the sentence already has, so a match
 * reaching it objects to markup rather than to wording. The same rule reading two words a comma joins
 * with no space between them is the defect it exists to find and is kept.
 */
class MarkedPunctuationTest {

    private static final RuleId SPACING = RuleId.of("LanguageTool", "COMMA_PARENTHESIS_WHITESPACE");

    @Test
    void omitsASpacingFindingAtTheMarkThatClosesAPhrase(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, SPACING).count(
                "|===%n|_K_ |_Subtotal, group K,_ the build artifacts of the project%n|==="
                    .formatted()
            )
        );
    }

    @Test
    void omitsASpacingFindingAtTheMarkThatClosesABoldPhrase(@TempDir Path workspace) {
        assertEquals(
            0,
            new EnglishFindings(workspace, SPACING).count(
                "|===%n|*K* |*Subtotal, group K,* the build artifacts of the project%n|===".formatted()
            )
        );
    }

    @Test
    void retainsASpacingFindingBetweenTwoWordsACommaJoins(@TempDir Path workspace) {
        assertEquals(
            1,
            new EnglishFindings(workspace, SPACING).count(
                "The rate,the term and the price of the offer are fixed for the year."
            )
        );
    }
}

package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Possessive {@code its} wording and contraction errors around the upstream rule's boundaries.
 */
class PossessiveItsTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "ITS_TO_IT_S");

    @Test
    void omitsAPossessiveBeforeANounSubtype(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "With its vulnerability scanner off, the plugin establishes no active check."
            )
        );
    }

    @Test
    void omitsItsOwnEvenWhenFootnoteMarkupChangesTheChunk(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The server keeps a schedule of its own.footnote:evidence[Supporting evidence.]"
            )
        );
    }

    @Test
    void retainsTheGenuineContractionPatterns(@TempDir Path workspace) {
        assertEquals(
            4,
            findings(
                workspace,
                """
                    If you don't understand it, its because you missed the context.

                    I have to do laundry while its still sunny.

                    In a village its impossible.

                    I enjoy skiing, but its just not my cup of tea.
                    """
            )
        );
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}

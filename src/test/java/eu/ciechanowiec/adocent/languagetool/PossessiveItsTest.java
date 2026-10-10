package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Possessive {@code its} wording and contraction errors around the upstream rule's boundaries.
 */
class PossessiveItsTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "ITS_TO_IT_S");

    @Test
    void acceptsThePossessiveBeforeALongList(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The club puts its long list into the portal."));
        assertEquals(0, findings(workspace, "The club puts its long\nlist into the portal."));
        assertEquals(0, findings(workspace, "The club puts its data into the portal."));
    }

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

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The parse binds each candidate to an outer item and its directly attached description list.",
            "The rule reads the record or its attached description list.",
            "The package carries the notice in its clearly named notice zone."
        }
    )
    void omitsACoordinatedOrAdverbModifiedPossessive(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, prose));
    }

    @ParameterizedTest
    @ValueSource(strings = "The run stopped and its directly finished.")
    void retainsAContractionNoNounFollows(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, prose));
    }

    /*
     * The engine reads this one sentence as several, so a place given in the checked text has to be
     * moved into the engine's sentence before it finds the token after its.
     */
    @Test
    void omitsItsOwnInALaterSentenceOfTheCheckedText(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "In a Polish document, `Prose.BuriedVerb` checks a light verb followed directly by the "
                    + "noun that names its action: [.lang-pl]_dokonać_ or [.lang-pl]_dokonywać_, "
                    + "[.lang-pl]_przeprowadzić_ or [.lang-pl]_przeprowadzać_, [.lang-pl]_podjąć_ or "
                    + "[.lang-pl]_podejmować_, and [.lang-pl]_wykonać_ or [.lang-pl]_wykonywać_, each paired "
                    + "with its own nouns, as in [.lang-pl]_dokonać analizy_ for [.lang-pl]_przeanalizować_ and "
                    + "[.lang-pl]_podjąć decyzję_ for [.lang-pl]_zdecydować_."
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

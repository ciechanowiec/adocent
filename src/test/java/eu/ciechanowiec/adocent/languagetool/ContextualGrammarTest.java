package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Contextual grammar boundaries exercised with synthetic examples.
 */
class ContextualGrammarTest {

    @Test
    void acceptsAPluralNounFollowedByAPreposition(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "APOSTROPHE_S",
                "The editors without training need help."
            )
        );
    }

    @Test
    void retainsAMissingPossessiveBeforeANoun(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "APOSTROPHE_S", "He bullied the teachers kids."));
    }

    @Test
    void acceptsTheObjectOfAnOpeningGerund(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "MASS_AGREEMENT",
                "Correcting work that doesn't meet a safety standard doesn't require a shutdown."
            )
        );
    }

    @Test
    void retainsAgreementAfterAnOpeningName(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "MASS_AGREEMENT", "Jim are good."));
    }

    @Test
    void acceptsAGerundWithDistinctRelativeAndMainPredicates(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "MASS_AGREEMENT", "Correcting work that fails checks consumes time."));
    }

    @Test
    void retainsTheMatchWhenAnAmbiguousPluralIsTheOnlyOtherApparentVerb(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "MASS_AGREEMENT", "Correcting work that fails checks."));
    }

    @Test
    void acceptsPermissionsInsideTheWordPressApplication(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "IN_FACEBOOK",
                "Files for authors carry access permissions in WordPress."
            )
        );
    }

    @Test
    void retainsTheCollocationForOtherPlatforms(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "IN_FACEBOOK", "Check it in Facebook."));
    }

    @Test
    void acceptsNoBeforeACodeModifiedNoun(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "NOW",
                "It carries defaults, but no dedicated `portal.example.org` storage module."
            )
        );
    }

    @Test
    void acceptsAPastParticipleBeforeTheCodeModifier(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "NOW",
                "It carries defaults, but no specified `portal.example.org` storage module."
            )
        );
    }

    @Test
    void retainsTheMatchWhenAPredicateFollowsTheCodeSpan(@TempDir Path workspace) {
        assertEquals(
            1, findings(
                workspace, "NOW",
                "It carries defaults, but no dedicated `portal.example.org` is available."
            )
        );
    }

    @Test
    void retainsNoWhenNoNounFollowsTheCodeModifier(@TempDir Path workspace) {
        assertEquals(
            1, findings(
                workspace, "NOW",
                "It carries defaults, but no dedicated `portal.example.org`."
            )
        );
    }

    @Test
    void retainsNoBeforeAModalVerb(@TempDir Path workspace) {
        assertEquals(1, findings(workspace, "NOW", "There no will be a park."));
    }

    @Test
    void acceptsAParticipleInsideAPrepositionalPossessive(@TempDir Path workspace) {
        assertEquals(
            0, findings(
                workspace, "ITS_TO_IT_S",
                "The package carries the required notice in its named notice zone."
            )
        );
    }

    private static long findings(Path workspace, String rule, String prose) {
        return new EnglishFindings(workspace, RuleId.of("LanguageTool", rule)).count(prose);
    }
}

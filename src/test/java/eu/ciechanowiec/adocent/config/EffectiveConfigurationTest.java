package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class EffectiveConfigurationTest {

    private static final int POLISH_WORDS = 35;

    private static final int POLISH_INDEX = 65;

    private static final int ENGLISH_WORDS = 45;

    private static final int ENGLISH_INDEX = 45;

    private static final int CONFIGURED_WORDS = 30;

    private static final RuleId SENTENCE_LENGTH = new RuleId("Readability", "SentenceLength");

    private static final RuleId INDEX = new RuleId("Readability", "Index");

    private static final RuleId HEADING_PUNCTUATION = new RuleId("Structure", "HeadingPunctuation");

    /*
     * The configuration resolution sequence decides every value on its own. Here one rule is switched
     * on by the language entry, its setting comes from the top-level entry that the language entry
     * says nothing about, and a second rule's setting comes from the built-in default that neither
     * entry mentions.
     */
    @Test
    void resolvesEveryValueIndependentlyOfTheOthers() {
        String written = """
            rules:
              Readability.SentenceLength:
                maxWords: 35
            languages:
              pl:
                rules:
                  Readability.SentenceLength: on
            """;
        EffectiveConfiguration polish = of(written, Language.POLISH);
        assertTrue(polish.enabled(SENTENCE_LENGTH));
        assertEquals(Optional.of(POLISH_WORDS), polish.setting(SENTENCE_LENGTH));
        assertEquals(Optional.of(POLISH_INDEX), polish.setting(INDEX));
    }

    @Test
    void takesASettingFromTheBuiltInDefaultWhenNothingConfiguresIt() {
        EffectiveConfiguration english = of("rules: {}\n", Language.ENGLISH);
        assertEquals(Optional.of(ENGLISH_WORDS), english.setting(SENTENCE_LENGTH));
        assertEquals(Optional.of(ENGLISH_INDEX), english.setting(INDEX));
    }

    @Test
    void givesNoSettingForARuleThatDeclaresNone() {
        EffectiveConfiguration english = of("rules: {}\n", Language.ENGLISH);
        assertEquals(Optional.empty(), english.setting(HEADING_PUNCTUATION));
    }

    @Test
    void enablesEveryRuleThatNothingSwitchesOff() {
        EffectiveConfiguration english = of("rules: {}\n", Language.ENGLISH);
        assertTrue(english.enabled(HEADING_PUNCTUATION));
    }

    @Test
    void letsALanguageEntrySwitchARuleOnThatTheTopLevelSwitchedOff() {
        String written = """
            rules:
              Structure.HeadingPunctuation: off
            languages:
              pl:
                rules:
                  Structure.HeadingPunctuation: on
            """;
        assertFalse(of(written, Language.ENGLISH).enabled(HEADING_PUNCTUATION));
        assertTrue(of(written, Language.POLISH).enabled(HEADING_PUNCTUATION));
    }

    @Test
    void treatsASettingsMappingAsSwitchingTheRuleOn() {
        String written = "rules:%n  Readability.SentenceLength:%n    maxWords: %d%n"
            .formatted(CONFIGURED_WORDS);
        EffectiveConfiguration english = of(written, Language.ENGLISH);
        assertTrue(english.enabled(SENTENCE_LENGTH));
        assertEquals(Optional.of(CONFIGURED_WORDS), english.setting(SENTENCE_LENGTH));
    }

    @Test
    void takesAFragmentWholeFromTheLanguageEntryRatherThanJoiningIt() {
        String written = """
            document:
              about: |-
                == About the Document

                English body.
            languages:
              pl:
                document:
                  about: |-
                    == O dokumencie
            """;
        assertEquals(
            Optional.of("== O dokumencie"),
            of(written, Language.POLISH).fragment("about")
        );
        assertEquals(
            Optional.of("== About the Document\n\nEnglish body."),
            of(written, Language.ENGLISH).fragment("about")
        );
    }

    @Test
    void takesAFragmentFromTheBuiltInConfigurationWhenNothingConfiguresIt() {
        EffectiveConfiguration english = of("rules: {}\n", Language.ENGLISH);
        assertTrue(english.fragment("header").orElseThrow().startsWith(":reproducible:"));
        assertTrue(english.fragment("about").orElseThrow().startsWith("== About the Document"));
    }

    private static EffectiveConfiguration of(String written, Language language) {
        JsonNode parsed = new YamlText(written).parsed();
        return new EffectiveConfiguration(parsed, new RuleCatalog(), language);
    }
}

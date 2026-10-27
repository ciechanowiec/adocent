package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.YamlText;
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

    private static final String LANGUAGE_TOOL = "LanguageTool";

    private static final RuleId SENTENCE_LENGTH = new RuleId("Readability", "SentenceLength");

    private static final RuleId INDEX = new RuleId("Readability", "Index");

    private static final RuleId HEADING_PUNCTUATION = new RuleId("Structure", "HeadingPunctuation");

    private static final RuleId NAMED = new RuleId(LANGUAGE_TOOL, "EN_A_VS_AN");

    private static final RuleId UNNAMED = new RuleId(LANGUAGE_TOOL, "EN_QUOTES");

    private static final String FILED = "TYPOS";

    private static final RuleId CONTRADICTING = new RuleId(LANGUAGE_TOOL, "SERIAL_COMMA_OFF");

    private static final RuleId OBJECTING = new RuleId(LANGUAGE_TOOL, "USELESS_THAT");

    private static final RuleId ARROWS = new RuleId(LANGUAGE_TOOL, "ARROWS");

    private static final RuleId MISSING_ARTICLE = new RuleId(
        LANGUAGE_TOOL, "ARTICLE_MISSING"
    );

    private static final RuleId INDIRECT_QUESTION = new RuleId(
        LANGUAGE_TOOL, "COMMA_WHICH"
    );

    private static final RuleId DASH_REPLACEMENT = new RuleId(
        LANGUAGE_TOOL, "HYPHEN_TO_EM_OR_COMMA"
    );

    private static final RuleId SPACED_HYPHEN = new RuleId(LANGUAGE_TOOL, "DYWIZ");

    private static final RuleId PURPOSE_INFINITIVE = new RuleId(LANGUAGE_TOOL, "USED_FOR_VBG");

    private static final RuleId CLOSING_REFLEXIVE = new RuleId(LANGUAGE_TOOL, "SIE_SENT_END");

    private static final RuleId RELATIVE_AGREEMENT = new RuleId(
        LANGUAGE_TOOL, "SINGULAR_THAT_WHICH_WHO_AGREEMENT"
    );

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

    /*
     * A category entry reaches every rule filed under it, and an entry naming one rule reaches that
     * rule alone, so the rule named outright keeps what it was named with and every other rule of
     * the category follows the category. Both directions are held to, because a resolution that
     * read the two the other way round would still pass one of them.
     */
    @Test
    void letsARuleNamedOutrightOverrideTheCategoryItIsFiledUnder() {
        String written = """
            rules:
              LanguageTool.category.TYPOS: off
              LanguageTool.EN_A_VS_AN: on
            """;
        EffectiveConfiguration english = filed(written);
        assertTrue(english.enabled(NAMED));
        assertFalse(english.enabled(UNNAMED));
    }

    @Test
    void letsARuleNamedOutrightBeSwitchedOffInsideACategoryThatIsOn() {
        String written = """
            rules:
              LanguageTool.category.TYPOS: on
              LanguageTool.EN_A_VS_AN: off
            """;
        EffectiveConfiguration english = filed(written);
        assertFalse(english.enabled(NAMED));
        assertTrue(english.enabled(UNNAMED));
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

    /*
     * LanguageTool writes the two sides of the serial-comma choice as a pair of rules, and the
     * built-in rules take the side that requires the comma. Shipping the other side on would leave
     * every English document objected to by one rule or the other, so it ships off while the rule
     * beside it, which contradicts nothing, ships on.
     */
    @Test
    void shipsALanguageToolRuleOffWhereABuiltInRuleContradictsIt() {
        EffectiveConfiguration english = of("rules: {}", Language.ENGLISH);
        assertFalse(english.enabled(CONTRADICTING));
        assertTrue(english.enabled(UNNAMED));
    }

    @Test
    void letsTheConfigurationFileTurnOnARuleThatABuiltInRuleContradicts() {
        String written = """
            rules:
              LanguageTool.SERIAL_COMMA_OFF: on
            """;
        assertTrue(of(written, Language.ENGLISH).enabled(CONTRADICTING));
    }

    /*
     * The rule reads a relative pronoun as a word a sentence could spare, which the writing of a
     * specification leans on to tell a reader where a clause begins. A rule of that kind ships off
     * for a reason of its own rather than for the reason a contradicting rule ships off, so both
     * kinds are read here.
     */
    @Test
    void shipsALanguageToolRuleOffWhereItObjectsToSoundDocumentation() {
        EffectiveConfiguration english = of("rules: {}", Language.ENGLISH);
        assertFalse(english.enabled(OBJECTING));
        assertFalse(english.enabled(ARROWS));
        assertFalse(english.enabled(MISSING_ARTICLE));
        assertFalse(english.enabled(INDIRECT_QUESTION));
        assertFalse(english.enabled(DASH_REPLACEMENT));
        assertFalse(english.enabled(RELATIVE_AGREEMENT));
        assertTrue(english.enabled(UNNAMED));
    }

    /*
     * The Polish rule objects to the spaced hyphen the typography contract names as the replacement
     * for a dash, exactly as its English counterpart does, so it ships off in a Polish document.
     */
    @Test
    void shipsThePolishSpacedHyphenRuleOff() {
        assertFalse(of("rules: {}", Language.POLISH).enabled(SPACED_HYPHEN));
    }

    /*
     * The English rule objects to a purpose infinitive after "used", and the Polish one to "się"
     * closing an impersonal clause. Both are standard in their language, so each ships off in a
     * document of its language and stays available to a project that turns it on.
     */
    @Test
    void shipsGrammarRulesOffWhereTheyObjectToStandardWordOrder() {
        assertFalse(of("rules: {}", Language.ENGLISH).enabled(PURPOSE_INFINITIVE));
        assertFalse(of("rules: {}", Language.POLISH).enabled(CLOSING_REFLEXIVE));
        String written = """
            rules:
              LanguageTool.SIE_SENT_END: on
            """;
        assertTrue(of(written, Language.POLISH).enabled(CLOSING_REFLEXIVE));
    }

    @Test
    void letsTheConfigurationFileTurnOnARuleObjectingToSoundDocumentation() {
        String written = """
            rules:
              LanguageTool.USELESS_THAT: on
            """;
        assertTrue(of(written, Language.ENGLISH).enabled(OBJECTING));
    }

    @Test
    void letsTheConfigurationFileTurnOnTheArrowRule() {
        String written = """
            rules:
              LanguageTool.ARROWS: on
            """;
        assertTrue(of(written, Language.ENGLISH).enabled(ARROWS));
    }

    private static EffectiveConfiguration of(String written, Language language) {
        JsonNode parsed = new YamlText(written).parsed();
        return new EffectiveConfiguration(parsed, new RuleCatalog(), language);
    }

    private static EffectiveConfiguration filed(String written) {
        return new EffectiveConfiguration(
            new YamlText(written).parsed(),
            new RuleCatalog(),
            Language.ENGLISH,
            new OneCategory()
        );
    }

    /*
     * Every LanguageTool rule is filed under one category, so which rule the category entry reaches
     * is settled here rather than by the LanguageTool release the build pins. A precedence test that
     * read the real categories would fail whenever an upstream release moved a rule between
     * categories, which is not what the test is holding.
     */
    private record OneCategory() implements LanguageToolRules {

        @Override
        public boolean declares(String upstreamId) {
            return true;
        }

        @Override
        public boolean covers(String category, Language language) {
            return FILED.equals(category);
        }

        @Override
        public Optional<String> categoryOf(String upstreamId, Language language) {
            return Optional.of(FILED);
        }
    }
}

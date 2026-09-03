package eu.ciechanowiec.adocent.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RuleCatalogTest {

    private static final int BUILT_IN_RULES = 148;

    private static final int WARNING_RULES = 6;

    private static final int ENGLISH_INDEX = 45;

    private static final int POLISH_INDEX = 65;

    @Test
    void carriesEveryBuiltInRule() {
        assertEquals(BUILT_IN_RULES, new RuleCatalog().rules().size());
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Structure, 17", "Markup, 28", "Prose, 39", "Terminology, 8", "Convention, 14",
            "Readability, 7", "Diagram, 7", "Citation, 7", "Source, 11", "English, 5", "Polish, 5"
        }
    )
    void carriesTheCountTheSpecificationGivesForEachGroup(String group, int expected) {
        long counted = new RuleCatalog().rules().stream()
            .filter(rule -> rule.id().group().equals(group))
            .count();
        assertEquals(expected, counted);
    }

    @Test
    void givesEveryRuleADistinctIdentifier() {
        List<BuiltInRule> rules = new RuleCatalog().rules();
        assertEquals(rules.size(), rules.stream().map(BuiltInRule::id).distinct().count());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Convention.DecimalPlaces", "Citation.Overreach", "Source.GitPinnedDraft",
            "Source.QuoteUnverifiable", "Source.QuoteOcr", "Prose.Restatement"
        }
    )
    void marksTheSixWarningRulesAsWarnings(String written) {
        assertEquals(Severity.WARNING, rule(written).severity());
    }

    @Test
    void marksEveryOtherRuleAsAnError() {
        long errors = new RuleCatalog().rules().stream()
            .filter(rule -> rule.severity() == Severity.ERROR)
            .count();
        assertEquals(BUILT_IN_RULES - WARNING_RULES, errors);
    }

    @Test
    void declaresExactlyTenNumericSettings() {
        long declared = new RuleCatalog().rules().stream()
            .filter(rule -> rule.setting().isPresent())
            .count();
        assertEquals(10, declared);
    }

    @Test
    void givesTheReadabilityIndexADifferentCapPerLanguage() {
        RuleSetting setting = rule("Readability.Index").setting().orElseThrow();
        assertEquals("max", setting.name());
        assertEquals(ENGLISH_INDEX, setting.builtInFor(Language.ENGLISH));
        assertEquals(POLISH_INDEX, setting.builtInFor(Language.POLISH));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Structure.SectionNesting, max, 5",
            "Structure.SectionBodyLength, maxWords, 600",
            "Structure.HeadingLength, maxWords, 8",
            "Readability.SentenceLength, maxWords, 45",
            "Readability.ParagraphSentences, max, 8",
            "Readability.ParagraphLength, maxMeanWords, 40",
            "Readability.OpenerRuns, max, 4",
            "Readability.NominalizationDensity, max, 7",
            "Readability.ConcreteVocabulary, maxMeanAbstractness, 70"
        }
    )
    void givesEachSettingTheDefaultTheSpecificationGives(String written, String name, int value) {
        RuleSetting setting = rule(written).setting().orElseThrow();
        assertEquals(name, setting.name());
        assertEquals(value, setting.builtInFor(Language.ENGLISH));
    }

    @Test
    void appliesALanguageRuleOnlyToThatLanguage() {
        BuiltInRule english = rule("English.Contractions");
        assertTrue(english.appliesTo(Language.ENGLISH));
        assertFalse(english.appliesTo(Language.POLISH));
    }

    @Test
    void appliesALanguageNeutralRuleToBothLanguages() {
        BuiltInRule neutral = rule("Structure.LoneSubsection");
        assertTrue(neutral.appliesTo(Language.ENGLISH));
        assertTrue(neutral.appliesTo(Language.POLISH));
    }

    @Test
    void givesEveryRuleANonBlankSummary() {
        assertTrue(new RuleCatalog().rules().stream().noneMatch(rule -> rule.summary().isBlank()));
    }

    @Test
    void givesEveryRuleARationaleAReferenceAndAFailingExample() {
        assertTrue(
            new RuleCatalog().rules().stream()
                .map(BuiltInRule::guidance)
                .allMatch(
                    guidance -> guidance.rationale().isPresent()
                        && guidance.reference().isPresent()
                        && guidance.failingExample().isPresent()
                )
        );
    }

    @Test
    void findsNoRuleOutsideTheCatalog() {
        assertEquals(Optional.empty(), new RuleCatalog().rule(new RuleId("Prose", "NoSuchRule")));
    }

    private static BuiltInRule rule(String written) {
        return new RuleCatalog().rules().stream()
            .filter(rule -> rule.id().toString().equals(written))
            .findFirst()
            .orElseThrow();
    }
}

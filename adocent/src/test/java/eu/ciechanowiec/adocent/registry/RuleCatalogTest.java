package eu.ciechanowiec.adocent.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class RuleCatalogTest {

    private static final int BUILT_IN_RULES = 201;

    private static final int WARNING_RULES = 5;

    private static final int NUMERIC_SETTINGS = 12;

    private static final int ENGLISH_INDEX = 45;

    private static final int POLISH_INDEX = 65;

    @Test
    void carriesEveryBuiltInRule() {
        assertEquals(BUILT_IN_RULES, new RuleCatalog().rules().size());
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Structure, 26", "Markup, 43", "Prose, 33", "Terminology, 9", "Convention, 18",
            "Readability, 7", "Diagram, 16", "Citation, 8", "Source, 16", "English, 6", "Polish, 19"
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
            "Source.QuoteUnverifiable", "Source.QuoteOcr"
        }
    )
    void marksTheFiveWarningRulesAsWarnings(String written) {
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
    void declaresExactlyTwelveNumericSettings() {
        long declared = new RuleCatalog().rules().stream()
            .filter(rule -> rule.setting().isPresent())
            .count();
        assertEquals(NUMERIC_SETTINGS, declared);
    }

    @Test
    void givesTheReadabilityIndexADifferentCapPerLanguage() {
        RuleSetting setting = rule("Readability.Index").setting().orElseThrow();
        assertEquals("max", setting.name());
        assertEquals(new SettingValue(ENGLISH_INDEX), setting.builtInFor(Language.ENGLISH));
        assertEquals(new SettingValue(POLISH_INDEX), setting.builtInFor(Language.POLISH));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Structure.SectionNesting, max, 5",
            "Structure.SiblingSections, max, 10",
            "Structure.SectionBodyLength, maxWords, 600",
            "Structure.DominantSubsection, maxRatio, 5",
            "Structure.HeadingLength, maxWords, 8",
            "Readability.SentenceLength, maxWords, 45",
            "Readability.ParagraphSentences, max, 8",
            "Readability.ParagraphLength, maxMeanWords, 40",
            "Readability.OpenerRuns, max, 4",
            "Readability.NominalizationDensity, max, 7",
            "Readability.ConcreteVocabulary, maxMeanAbstractness, 68"
        }
    )
    void givesEachSettingTheDefaultTheSpecificationGives(String written, String name, int value) {
        RuleSetting setting = rule(written).setting().orElseThrow();
        assertEquals(name, setting.name());
        assertEquals(new SettingValue(value), setting.builtInFor(Language.ENGLISH));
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
                .flatMap(guidance -> Stream.of(guidance.rationale(), guidance.reference(), guidance.failingExample()))
                .noneMatch(String::isBlank)
        );
    }

    @Test
    void findsNoRuleOutsideTheCatalog() {
        assertEquals(Optional.empty(), new RuleCatalog().rule(new RuleId("Prose", "NoSuchRule")));
    }

    @Test
    void refusesAnIdentifierThatDisagreesWithItsComponents() {
        JsonNode entries = new CarriedJson("built-in-rules").parsed();
        ((ObjectNode) entries.get(0)).put("id", "Structure.WrongName");
        assertThrows(FailedRunException.class, () -> new RuleCatalog(entries));
    }

    private static BuiltInRule rule(String written) {
        return new RuleCatalog().rules().stream()
            .filter(rule -> rule.id().toString().equals(written))
            .findFirst()
            .orElseThrow();
    }
}

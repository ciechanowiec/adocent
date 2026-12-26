package eu.ciechanowiec.adocent.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/*
 * One problem draws one finding. A finding is dropped only when the rule covering it reports words
 * starting at the same place, so a finding of the same rule elsewhere, a finding the covering rule
 * does not cover, and a finding no covering rule repeats all stay.
 */
class CoveredFindingsTest {

    private static final Path PATH = Path.of("notes.adoc");

    private static final String LANGUAGE_TOOL = "LanguageTool";

    private static final int LINE = 3;

    private static final int COLUMN = 12;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Convention.Clock|Convention.DateCase
            Convention.Clock|Convention.DateSpacing
            Prose.RelativeTime|Prose.TooWordy
            English.AmericanSpelling|LanguageTool.MORFOLOGIK_RULE_EN_US
            Prose.TooWordy|LanguageTool.WITH_THE_EXCEPTION_OF
            Prose.TooWordy|LanguageTool.W_CHWILI_OBECNEJ
            Prose.Repetition|LanguageTool.ENGLISH_WORD_REPEAT_RULE
            Prose.Repetition|LanguageTool.WORD_REPEAT_RULE
            Terminology.Diacritical|LanguageTool.CAFE_DIACRITIC
            Terminology.WordList|LanguageTool.WIFI
            """
    )
    void dropsAFindingTheCoveringRuleRepeatsAtTheSamePlace(String covering, String covered) {
        RaisedFinding kept = raised(covering, LINE, COLUMN);
        assertEquals(List.of(kept), CoveredFindings.kept(List.of(kept, raised(covered, LINE, COLUMN))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Convention.Clock|Convention.DateCase|3|13
            Convention.Clock|Convention.DateCase|4|12
            English.AmericanSpelling|LanguageTool.MORFOLOGIK_RULE_PL_PL|3|12
            Terminology.WordList|LanguageTool.MORFOLOGIK_RULE_PL_PL|3|12
            Prose.TooWordy|LanguageTool.MORFOLOGIK_RULE_EN_US|3|12
            Convention.DateCase|Convention.DateSpacing|3|12
            """
    )
    void keepsAFindingNoCoveringRuleRepeats(String other, String reported, int line, int column) {
        List<RaisedFinding> found = List.of(raised(other, LINE, COLUMN), raised(reported, line, column));
        assertEquals(found, CoveredFindings.kept(found));
    }

    @Test
    void keepsTheCoveredFindingWhenTheCoveringRuleRaisedNothing() {
        List<RaisedFinding> found = List.of(
            raised("Convention.DateCase", LINE, COLUMN), raised("Convention.DateSpacing", LINE, COLUMN),
            raised("LanguageTool.W_CHWILI_OBECNEJ", 5, 1)
        );
        assertEquals(found, CoveredFindings.kept(found));
    }

    @Test
    void dropsEveryRuleAChainOfCoveringRulesRepeats() {
        RaisedFinding time = raised("Prose.RelativeTime", 7, 1);
        assertEquals(
            List.of(time), CoveredFindings.kept(
                List.of(raised("Prose.TooWordy", 7, 1), time, raised("LanguageTool.W_CHWILI_OBECNEJ", 7, 1))
            )
        );
    }

    /*
     * Each pair names a built-in rule of the catalog and rules the engine declares for a language the
     * built-in rule applies to, so no entry of the policy names a rule that never runs beside it.
     */
    @Test
    void namesRulesThatRunTogether() {
        RuleCatalog catalog = new RuleCatalog();
        CoveredFindings.covered().forEach((covering, covered) -> assertRunBeside(catalog, covering, covered));
    }

    private static void assertRunBeside(RuleCatalog catalog, RuleId covering, Iterable<RuleId> covered) {
        BuiltInRule rule = catalog.rule(covering).orElseThrow();
        covered.forEach(
            identifier -> assertTrue(
                runsBeside(rule, identifier, catalog), "%s beside %s".formatted(identifier, covering)
            )
        );
    }

    private static boolean runsBeside(BuiltInRule rule, RuleId identifier, RuleCatalog catalog) {
        return Stream.of(Language.values()).filter(rule::appliesTo).anyMatch(
            language -> LANGUAGE_TOOL.equals(identifier.group())
                ? new LanguageToolCatalog(language).available().contains(identifier)
                : catalog.rule(identifier).filter(other -> other.appliesTo(language)).isPresent()
        );
    }

    private static RaisedFinding raised(String rule, int line, int column) {
        return new RaisedFinding(
            RuleId.written(rule).orElseThrow(),
            new Finding(new SourceSpan(PATH, line, column, line, column + 3), "Say it once.", Optional.empty()),
            Severity.ERROR
        );
    }
}

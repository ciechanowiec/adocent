package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.Rule;

class UpstreamCompatibilityTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Each volunteer receives their badge at the entrance.",
            "Each of the students remembered their homework.",
            "The guide covers pages 5 - 10.",
            "The service operates from 8am - 5pm UTC.",
            "The team visited the client on 7 October 2040.",
            "The team visited the client on October 7, 2040."
        }
    )
    @SneakyThrows
    void preservesSingularTheirPlainRangesAndReportRelativePast(String sentence) {
        Set<String> conflicts = Set.of(
            "AGREEMENT_THEIR_HIS", "DASH_RULE", "DATE_FUTURE_VERB_PAST", "DATE_FUTURE_VERB_PAST_US"
        );
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).check(sentence).stream()
                .noneMatch(match -> conflicts.contains(match.getRule().getId()))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"To jest ważne... o ile mi wiadomo.", "To jest ważne..."})
    @SneakyThrows
    void preservesBothPolishThreePeriodPositions(String sentence) {
        assertTrue(
            new LanguageToolEngine().startedFor(Language.POLISH).check(sentence).stream()
                .noneMatch(match -> "PL_ELLIPSIS".equals(match.getRule().getId()))
        );
    }

    @Test
    void neverSelectsTheMachineCalendarTensePredicates() {
        JLanguageTool engine = new LanguageToolEngine().startedFor(Language.ENGLISH);
        Set<String> clocks = Set.of("DATE_FUTURE_VERB_PAST", "DATE_FUTURE_VERB_PAST_US");
        assertTrue(engine.getAllRules().stream().map(Rule::getId).anyMatch(clocks::contains));
        assertFalse(engine.getAllActiveRules().stream().map(Rule::getId).anyMatch(clocks::contains));
    }

    @Test
    void preservesTheOtherEnglishAndPolishDashPatternsWithoutChangingTheirLevel() {
        assertEquals(
            Set.of("DASH_RULE[1]", "DASH_RULE[2]", "DASH_RULE[3]", "DASH_RULE[4]"),
            new LanguageToolEngine().startedFor(Language.ENGLISH).getAllActiveRules().stream()
                .filter(rule -> "DASH_RULE".equals(rule.getId())).map(Rule::getFullId).collect(Collectors.toSet())
        );
        assertTrue(
            new LanguageToolEngine().startedFor(Language.POLISH).getAllActiveRules().stream()
                .anyMatch(rule -> "DASH_RULE".equals(rule.getId()))
        );
    }

    @Test
    @SneakyThrows
    void retainsTheByBeGrammarCorrection() {
        JLanguageTool engine = new LanguageToolEngine().startedFor(Language.ENGLISH);
        assertTrue(
            engine.getAllActiveRules().stream().anyMatch(rule -> "BY_PASSIVE_PARTICIPLE_BE".equals(rule.getId()))
        );
        assertTrue(
            engine.check("The record can by updated.").stream()
                .anyMatch(match -> "BY_BUY".equals(match.getRule().getId()))
        );
        assertFalse(
            engine.check("The record can be updated.").stream()
                .anyMatch(match -> "BY_BUY".equals(match.getRule().getId()))
        );
    }

    @Test
    @SneakyThrows
    void retainsTenseCorrectionsWithAnExplicitFinishedTimeExpression() {
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).check("She leaves school last year.").stream()
                .anyMatch(match -> "MISSING_PAST_TENSE".equals(match.getRule().getId()))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The sample was damaged.", "The records were archived.", "The bookkeeper was praised by the manager."
        }
    )
    @SneakyThrows
    void retainsTheNormalLevelPassiveBoundary(String sentence) {
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH).check(sentence).stream()
                .noneMatch(
                    match -> match.getRule().getId().startsWith("PASSIVE_VOICE")
                        || "REP_PASSIVE_VOICE".equals(match.getRule().getId())
                )
        );
    }

    @Test
    @SneakyThrows
    void preservesPriorCapabilityWithAnUnknownOperator() {
        assertTrue(
            new LanguageToolEngine().startedFor(Language.ENGLISH)
                .check(
                    "The operator's identity is unknown. The records had been able to be recovered before the repair."
                )
                .stream().noneMatch(match -> "ABLE_TO_PASSIVE".equals(match.getRule().getId()))
        );
    }

    @Test
    @SneakyThrows
    void retainsExplicitWeekdayDateConsistency() {
        JLanguageTool engine = new LanguageToolEngine().startedFor(Language.ENGLISH);
        assertTrue(
            engine.check("The meeting was held on Monday, 7 October 2014.").stream()
                .anyMatch(match -> "EN_DATE_WEEKDAY".equals(match.getRule().getId()))
        );
        assertFalse(
            engine.check("The meeting was held on Tuesday, 7 October 2014.").stream()
                .anyMatch(match -> "EN_DATE_WEEKDAY".equals(match.getRule().getId()))
        );
    }
}

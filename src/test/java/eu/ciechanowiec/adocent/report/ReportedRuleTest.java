package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * A rule is listed as running only where both answers the specification defines say so, which is the
 * same pair of answers a lint run reads before executing a rule.
 */
class ReportedRuleTest {

    private static final String LISTED = """
        [
          {
            "id": "Prose.Nonwords",
            "group": "Prose",
            "severity": "error",
            "enabled": {"en": true, "pl": true},
            "applicable": {"en": true, "pl": false},
            "effectiveSettings": {"en": {}, "pl": {}}
          }
        ]
        """;

    @Test
    void readsTheIdentityAndTheSeverityOfARule() {
        ReportedRule rule = ReportedRule.listedIn(LISTED).getFirst();
        assertEquals("Prose.Nonwords", rule.id());
        assertEquals("Prose", rule.group());
        assertEquals(Severity.ERROR, rule.severity());
    }

    @Test
    void listsOnlyTheLanguagesThatBothEnableTheRuleAndHaveItApply() {
        assertEquals(List.of("en"), ReportedRule.listedIn(LISTED).getFirst().enabled());
    }

    @Test
    void readsARuleNoLanguageRunsAsOneThatDoesNotRun() {
        ReportedRule rule = ReportedRule
            .listedIn(LISTED.replace("{\"en\": true, \"pl\": true}", "{\"en\": false, \"pl\": false}"))
            .getFirst();
        assertFalse(rule.runs());
        assertEquals(List.of(), rule.enabled());
    }

    @Test
    void readsARuleBothLanguagesRunAsOneThatRuns() {
        ReportedRule rule = ReportedRule
            .listedIn(LISTED.replace("{\"en\": true, \"pl\": false}", "{\"en\": true, \"pl\": true}"))
            .getFirst();
        assertTrue(rule.runs());
        assertEquals(List.of("en", "pl"), rule.enabled());
    }

    @Test
    void handsOutNoLanguageListACallerCanChange() {
        List<String> handed = ReportedRule.listedIn(LISTED).getFirst().enabled();
        assertThrows(UnsupportedOperationException.class, handed::clear);
    }

    @Test
    void rendersBooleanAndNumericValuesWithoutCoercion() {
        String json = LISTED.replace(
            "\"en\": {}, \"pl\": {}",
            "\"en\": {\"expandInEachSection\": false, \"max\": 4}, \"pl\": {}"
        );
        ReportedRule rule = ReportedRule.listedIn(json).getFirst();
        String line = new RuleEntry(rule, Column.of(rule.id())).line(new Decoration(false));
        assertTrue(line.contains("en:expandInEachSection=false"), line);
        assertTrue(line.contains("en:max=4"), line);
    }

    @Test
    void stopsTheRunWhenTheListingCannotBeRead() {
        assertThrows(
            FailedRunException.class,
            () -> ReportedRule.listedIn("Reading the effective registry")
        );
    }
}

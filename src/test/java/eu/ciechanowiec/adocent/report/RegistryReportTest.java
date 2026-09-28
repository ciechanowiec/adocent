package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Severity;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * What a person reads when they ask which rules this repository runs.
 */
class RegistryReportTest {

    /*
     * The registry holds one upstream rule whose ID is longer than a terminal is wide, and this is
     * long enough to stand for it.
     */
    private static final int WIDER_THAN_A_TERMINAL = 90;

    private static final Elapsed TOOK = new Elapsed(Duration.ofMillis(5200));

    private static final Decoration PLAIN = new Decoration(false);

    private static final ReportedRule NONWORDS = new ReportedRule(
        "Prose.Nonwords", "Prose", Severity.ERROR, List.of("en", "pl")
    );

    private static final ReportedRule BURIED = new ReportedRule(
        "Prose.BuriedVerb", "Prose", Severity.ERROR, List.of("en")
    );

    private static final ReportedRule CITATION = new ReportedRule(
        "Citation.Overreach", "Citation", Severity.WARNING, List.of("pl")
    );

    @Test
    void writesEveryRuleWithItsSeverityAndTheLanguagesItRunsIn() {
        String line = lineOf(written(List.of(NONWORDS)), "Prose.Nonwords");
        assertTrue(line.contains("error"), line);
        assertTrue(line.contains("en pl"), line);
    }

    @Test
    void groupsTheRulesTheWayTheirIdentitiesGroupThem() {
        List<String> lines = written(List.of(NONWORDS, BURIED, CITATION));
        assertEquals("Prose", lines.getFirst());
        assertTrue(lines.contains("Citation"), String.join("\n", lines));
    }

    @Test
    void omitsARuleNoLanguageRunsFromTheListingAndCounts() {
        ReportedRule disabled = new ReportedRule("Citation.Overreach", "Citation", Severity.WARNING, List.of());
        String report = String.join("\n", written(List.of(disabled)));
        assertFalse(report.contains("Citation"), report);
        assertTrue(report.contains("0 rules available · English: 0 rules · Polish: 0 rules"), report);
    }

    @Test
    void countsAvailableIdentitiesOnceOverallAndOncePerLanguage() {
        List<String> lines = written(List.of(NONWORDS, BURIED, CITATION));
        String summary = lines.get(lines.size() - 2);
        assertTrue(summary.contains("3 rules available · English: 2 rules · Polish: 2 rules"), summary);
    }

    @Test
    void closesTheListingWithHowLongTheRunTook() {
        assertTrue(written(List.of(NONWORDS)).getLast().contains("Registry read in 5.2s"));
    }

    /*
     * Each group is laid out against its own widest rule ID. The registry holds one upstream rule
     * whose ID is longer than a terminal is wide, and one column measured against it would push every
     * language of every other rule off the screen.
     */
    @Test
    void laysOutEachGroupAgainstItsOwnWidestIdentity() {
        ReportedRule sprawling = new ReportedRule(
            "LanguageTool." + "X".repeat(WIDER_THAN_A_TERMINAL), "LanguageTool", Severity.ERROR,
            List.of("en")
        );
        List<String> lines = written(List.of(NONWORDS, sprawling));
        assertTrue(lineOf(lines, "Prose.Nonwords").length() < sprawling.id().length());
    }

    @Test
    void handsOutNoRuleListACallerCanChange() {
        List<ReportedRule> handed = new RegistryReport(List.of(NONWORDS), TOOK).rules();
        assertEquals(List.of(NONWORDS), handed);
        assertTrue(handed.getClass().getName().contains("Immutable"), handed.getClass().getName());
    }

    private static List<String> written(List<ReportedRule> rules) {
        return new RegistryReport(rules, TOOK).text(PLAIN).lines().toList();
    }

    private static String lineOf(List<String> lines, String identifier) {
        return lines.stream().filter(line -> line.contains(identifier)).findFirst().orElseThrow();
    }
}

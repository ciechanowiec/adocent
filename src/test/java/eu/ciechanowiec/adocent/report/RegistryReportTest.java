package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Severity;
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

    private static final ReportedRule MARKETING = new ReportedRule(
        "Prose.Marketing", "Prose", Severity.ERROR, List.of("en", "pl")
    );

    private static final ReportedRule RESTATEMENT = new ReportedRule(
        "Prose.Restatement", "Prose", Severity.WARNING, List.of("en")
    );

    private static final ReportedRule CITATION = new ReportedRule(
        "Citation.Overreach", "Citation", Severity.ERROR, List.of()
    );

    @Test
    void writesEveryRuleWithItsSeverityAndTheLanguagesItRunsIn() {
        String line = lineOf(written(List.of(MARKETING)), "Prose.Marketing");
        assertTrue(line.contains("error"), line);
        assertTrue(line.contains("en pl"), line);
    }

    @Test
    void groupsTheRulesTheWayTheirIdentitiesGroupThem() {
        List<String> lines = written(List.of(MARKETING, RESTATEMENT, CITATION));
        assertEquals("Prose", lines.getFirst());
        assertTrue(lines.contains("Citation"), String.join("\n", lines));
    }

    @Test
    void saysThatARuleNoLanguageRunsIsOff() {
        String line = lineOf(written(List.of(CITATION)), "Citation.Overreach");
        assertTrue(line.contains("off"), line);
        assertFalse(line.contains("en"), line);
    }

    @Test
    void countsTheRulesAndTheOnesALintRunExecutes() {
        List<String> lines = written(List.of(MARKETING, RESTATEMENT, CITATION));
        String summary = lines.get(lines.size() - 2);
        assertTrue(summary.contains("3 rules in the effective registry"), summary);
        assertTrue(summary.contains("2 of them executed by a lint run"), summary);
    }

    @Test
    void closesTheListingWithHowLongTheRunTook() {
        assertTrue(written(List.of(MARKETING)).getLast().contains("Registry read in 5.2s"));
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
        List<String> lines = written(List.of(MARKETING, sprawling));
        assertTrue(lineOf(lines, "Prose.Marketing").length() < sprawling.id().length());
    }

    @Test
    void handsOutNoRuleListACallerCanChange() {
        List<ReportedRule> handed = new RegistryReport(List.of(MARKETING), TOOK).rules();
        assertEquals(List.of(MARKETING), handed);
        assertTrue(handed.getClass().getName().contains("Immutable"), handed.getClass().getName());
    }

    private static List<String> written(List<ReportedRule> rules) {
        return new RegistryReport(rules, TOOK).text(PLAIN).lines().toList();
    }

    private static String lineOf(List<String> lines, String identifier) {
        return lines.stream().filter(line -> line.contains(identifier)).findFirst().orElseThrow();
    }
}

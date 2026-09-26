package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Severity;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * What a person reads after a lint run. The two decorations are read side by side wherever the words
 * are the thing being proven, because a report captured into a file has to say what the terminal said.
 */
class FindingsReportTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String ESCAPE = "\033[";

    private static final Elapsed TOOK = new Elapsed(Duration.ofMillis(20_401));

    private static final Decoration PLAIN = new Decoration(false);

    private static final Decoration DECORATED = new Decoration(true);

    private static final ReportedFinding REPEATED = new ReportedFinding(
        DOCUMENT, "Prose.Repetition", "'is is' repeats the same word twice in a row", 58, 1,
        Severity.ERROR
    );

    private static final ReportedFinding ROUNDED = new ReportedFinding(
        DOCUMENT, "Convention.DecimalPlaces",
        "'0.5' is rounded to fewer decimal places than the claim it supports needs", 1557, 560,
        Severity.WARNING
    );

    private static final ReportedFinding INCLUDED = new ReportedFinding(
        "chapter.adoc", "Prose.Nonwords", "'irregardless' is not standard English", 4, 12, Severity.ERROR
    );

    @Test
    void writesWhereAFindingWasRaisedAndWhatItSays() {
        List<String> lines = written(List.of(REPEATED));
        assertTrue(lines.get(1).contains("58:1"), lines.get(1));
        assertTrue(lines.get(1).contains("Prose.Repetition"), lines.get(1));
        assertTrue(lines.get(2).contains("'is is' repeats the same word twice in a row"), lines.get(2));
    }

    /*
     * The message of a finding starts where the severity of the line above it starts, so the two lines
     * of one finding read as one entry rather than as two.
     */
    @Test
    void alignsTheMessageOfAFindingUnderTheSeverityAboveIt() {
        List<String> lines = written(List.of(REPEATED, ROUNDED));
        assertEquals(lines.get(1).indexOf("error"), indent(lines.get(2)));
        assertEquals(lines.get(3).indexOf("warning"), indent(lines.get(4)));
    }

    @Test
    void groupsTheFindingsByTheFileTheyWereRaisedAgainst() {
        List<String> lines = written(List.of(REPEATED, INCLUDED));
        assertEquals(DOCUMENT, lines.getFirst());
        assertTrue(lines.contains("chapter.adoc"), String.join("\n", lines));
    }

    @Test
    void countsTheFindingsOfEachSeverityInTheSummary() {
        String summary = summary(written(List.of(REPEATED, ROUNDED, INCLUDED)));
        assertTrue(summary.contains("3 findings in " + DOCUMENT), summary);
        assertTrue(summary.contains("2 errors, 1 warning"), summary);
    }

    @Test
    void leavesOutTheSeverityNoFindingCarries() {
        String summary = summary(written(List.of(ROUNDED)));
        assertTrue(summary.contains("1 finding in"), summary);
        assertFalse(summary.contains("error"), summary);
    }

    @Test
    void saysThatARunFoundNothingRatherThanListingNothing() {
        List<String> lines = written(List.of());
        assertEquals("No findings in " + DOCUMENT, lines.getFirst());
        assertEquals(2, lines.size(), String.join("\n", lines));
    }

    @Test
    void closesEveryReportWithHowLongTheRunTook() {
        assertTrue(written(List.of(REPEATED)).getLast().contains("Lint took 20.4s"));
        assertTrue(written(List.of()).getLast().contains("Lint took 20.4s"));
    }

    /*
     * The words of a report do not depend on the terminal it reaches. What depends on the terminal is
     * the color and the marks, so a report captured into a file carries every word and no escape.
     */
    @Test
    void writesTheSameWordsWithAndWithoutDecoration() {
        String plain = new FindingsReport(List.of(REPEATED, ROUNDED), DOCUMENT, TOOK).text(PLAIN);
        String decorated = new FindingsReport(List.of(REPEATED, ROUNDED), DOCUMENT, TOOK)
            .text(DECORATED);
        assertFalse(plain.contains(ESCAPE), plain);
        assertTrue(decorated.contains(ESCAPE));
        assertEquals(plain.lines().count(), decorated.lines().count());
        assertTrue(decorated.contains("Convention.DecimalPlaces"), decorated);
    }

    @Test
    void handsOutNoFindingListACallerCanChange() {
        List<ReportedFinding> handed = new FindingsReport(List.of(REPEATED), DOCUMENT, TOOK).findings();
        assertEquals(List.of(REPEATED), handed);
        assertTrue(handed.getClass().getName().contains("Immutable"), handed.getClass().getName());
    }

    private static List<String> written(List<ReportedFinding> findings) {
        return new FindingsReport(findings, DOCUMENT, TOOK).text(PLAIN).lines().toList();
    }

    private static String summary(List<String> lines) {
        return lines.get(lines.size() - 2);
    }

    private static int indent(String line) {
        return line.length() - line.stripLeading().length();
    }
}

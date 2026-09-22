package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Contexts whose digits or count words don't state a count.
 */
class InferencePrefixContextTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[source,Source]]_Source_
        [horizontal.source-fields]
        Type:: Report
        """;

    @Test
    void acceptsAnIsoDateAsSomethingOtherThanACount(@TempDir Path workspace) {
        String document = cited("The launch happens on 2027-03-14", "14 March 2027");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAClockTimeAsSomethingOtherThanACount(@TempDir Path workspace) {
        String document = cited("Support runs from 09:00 to 18:00", "support runs from 9 am to 6 pm");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsASemanticVersionAsSomethingOtherThanACount(@TempDir Path workspace) {
        String document = cited("Nextcloud 31.0.2 is installed", "Nextcloud is installed");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAMonthAndYearAsSomethingOtherThanACount(@TempDir Path workspace) {
        String document = cited("Traffic rose during March 2027", "traffic rose during the month");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAYearClosingTheNameOfATournament(@TempDir Path workspace) {
        String document = cited(
            "The team built the platform for the Lakeside Games 2026 tournament",
            "the team built the platform for the tournament"
        );
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsAYearClosingTheNameOfARoadmap(@TempDir Path workspace) {
        String document = cited(
            "The roadmap serves Horizon 2035 across the federation", "the roadmap serves the horizon"
        );
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void readsAYearNoNameClosesAsTheCountItStates(@TempDir Path workspace) {
        String document = cited("The engagement ends in 2027", "the engagement ends");
        assertEquals(1, raised(workspace, document).size());
    }

    @Test
    void acceptsDigitsInsideAReferenceIdentifier(@TempDir Path workspace) {
        String document = cited(
            "The recommendation follows xref:#cr-04[Change Request CR-04]",
            "the recommendation follows the advice"
        );
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void acceptsASpelledCountInsideAHyphenatedCompound(@TempDir Path workspace) {
        String document = cited("The account requires two-factor authentication", "two_fa_forced_roles");
        assertEquals(List.of(), raised(workspace, document));
    }

    private static String cited(String claim, String quote) {
        return "= Notes%n%n%s.footnote:evidence[<<source>>, row: \"+%s+\".]%n".formatted(claim, quote);
    }

    private static List<String> raised(Path workspace, String document) {
        return new CitationWorkspace(workspace).raised(document + SOURCES, new InferencePrefix());
    }
}

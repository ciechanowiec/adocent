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

    @Test
    void normalizesGroupingSeparatorsBeforeComparingCounts(@TempDir Path workspace) {
        String document = cited("The account records 412,806 visitors", "412806 visitors");
        assertEquals(List.of(), raised(workspace, document));
    }

    @Test
    void reportsAGroupedCountMissingFromTheQuote(@TempDir Path workspace) {
        String document = cited("The account records 412,806 visitors", "412805 visitors");
        assertEquals(
            List.of(
                "The claim states \"412,806\", which no quote the footnote cites states, so the "
                    + "claim is an inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, document)
        );
    }

    private static String cited(String claim, String quote) {
        return "= Notes%n%n%s.footnote:evidence[<<source>>, row: \"+%s+\".]%n".formatted(claim, quote);
    }

    private static List<String> raised(Path workspace, String document) {
        return new CitationWorkspace(workspace).raised(document, new InferencePrefix());
    }
}

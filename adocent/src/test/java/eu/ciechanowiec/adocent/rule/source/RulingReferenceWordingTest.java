package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Both languages omit report-series and database locators without rewriting source evidence.
 */
class RulingReferenceWordingTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsProseOrdinaryNotesAndCitationLocators(Language language, @TempDir Path root) {
        String body = language == Language.POLISH
            ? "Sąd przywołał OSNC 2019, nr 12, poz. 118.\n\nOpis.footnote:[Sąd przywołał LEX nr 123.]\n\n"
            : "The court cited OSNC 2019, nr 12, poz. 118.\n\nThe note.footnote:[The court cited LEX nr 123.]\n\n";
        String text = body + "Text.footnote:[<<record>>, Legalis nr 456: \"+OSNP 2020, nr 1, poz. 2+\".]\n\n"
            + sourceRecord(language, "Report", "Record");
        List<Finding> found = findings(root, language, text);
        assertEquals(3, found.size(), found.toString());
        assertTrue(
            found.stream().allMatch(
                finding -> finding.message().contains(language == Language.ENGLISH ? "source record" : "wykazie źródeł")
            )
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesQuotationsTechnicalLiteralsAndExactSourceTitles(Language language, @TempDir Path root) {
        String text = """
            [quote]
            ____
            OSNC 2019, nr 12, poz. 118; LEX nr 123.
            ____

            Text.footnote:[<<record>>, page 1: "+OSNP 2020, nr 1, poz. 2+".]

            _OSNC 2019_ `LEX nr 123`.

            """ + sourceRecord(language, "Report", "OSNC 2019");
        assertEquals(List.of(), findings(root, language, text));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesPublicationMetadataForeignRecordsAndUnnumberedOrdinaryWords(Language language, @TempDir Path root) {
        String text = "OSNC LEX Legalis ABC 2019.\n\n" + sourceRecord(language, "Publication", "OSNC 2019");
        assertEquals(List.of(), findings(root, language, text));
        String foreign = sourceRecord(language, "Legal source", "Foreign court")
            + (language == Language.POLISH ? "Identyfikator" : "Identifier") + ":: LEX nr 123\n";
        assertEquals(List.of(), findings(root, language, foreign));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void rejectsDeclaredReportVariantsAndPreservesQuotedNoteMacros(Language language, @TempDir Path root) {
        for (String reference : List.of("OSNC-ZD 2020", "OTK ZU nr 3/A/2012", "LEX 123", "Legalis nr. 123")) {
            assertEquals(1, findings(root, language, reference + ".").size(), reference);
        }
        assertEquals(
            List.of(), findings(
                root, language,
                "[quote]\n____\nText.footnote:[LEX nr 123.]\n____\n"
            )
        );
    }

    private static List<Finding> findings(Path root, Language language, String text) {
        SourceReading reading = new SourceWorkspace(root, language).reading("= Document\n\n" + text);
        return new RulingReferences(reading.parsed()).findings();
    }

    private static String sourceRecord(Language language, String type, String title) {
        String fields = language == Language.POLISH ? "Tytuł:: " + title + "\nTyp:: "
            + polishType(type) + "\nNie zarchiwizowano:: papier\n"
            : "Title:: " + title + "\nType:: " + type + "\nNot archived:: paper\n";
        return "[bibliography]\n== " + (language == Language.POLISH ? "Źródła" : "Sources")
            + "\n\n. [[record,Record]]_Record_\n[horizontal.source-fields]\n" + fields;
    }

    private static String polishType(String type) {
        return Map.of("Publication", "Publikacja", "Legal source", "Źródło prawa").getOrDefault(type, "Raport");
    }
}

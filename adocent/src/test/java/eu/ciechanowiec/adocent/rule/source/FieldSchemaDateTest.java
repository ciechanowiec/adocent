package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.BasicFieldShape;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FieldSchemaDateTest {

    private static final String REPORT = "Report";

    @ParameterizedTest
    @CsvSource({"Report, Date, 2028-08", "Email, Sent on, 2028-08-31T17:00", "Email, Sender, broken"})
    @SneakyThrows
    void explainsTheRequiredFieldShape(String type, String field, String value, @TempDir Path workspace) {
        String fields = fields(type, field, value);
        Path file = workspace.resolve("fields.adoc");
        Files.writeString(
            file, "= Fields\n\n[[sources]]\n== Sources\n\n"
                + ". [[record,Record]]_Record_\n[horizontal.source-fields]\nType:: " + type
                + "\n" + fields + "\nNot archived:: paper copy\n"
        );
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        List<Finding> found = new FieldSchema(repository).findings(document);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("Sender".equals(field) ? "an email address" : "31 August 2028"));
    }

    private static String fields(String type, String field, String value) {
        if (REPORT.equals(type)) {
            return "Date:: " + value;
        }
        String sender = "Sender".equals(field) ? value : "sender@example.invalid";
        String sent = "Sent on".equals(field) ? value : "31 August 2028 17:00 UTC";
        return "Sender:: " + sender + "\nSent on:: " + sent;
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 August 2028", "1 January 2028", "29 February 2028"})
    void acceptsFullDates(String value) {
        assertTrue(BasicFieldShape.PARTIAL_DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2028", "August 2028", "31 August 2028"})
    void acceptsOnlyTheAvailablePrecision(String value) {
        assertTrue(BasicFieldShape.PARTIAL_DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2028-08-31", "August 31, 2028", "01 August 2028", "31st August 2028", "31 Aug 2028"})
    void rejectsOldOrNonconformingDates(String value) {
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"31 August 2028 17:00 UTC", "31 August 2028 17:00:25Z", "31 August 2028 17:00 +02:00",
            "31 August 2028 17:00 Europe/Warsaw"}
    )
    void preservesTimePrecisionAndZones(String value) {
        assertTrue(BasicFieldShape.MOMENT.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 sierpnia 2028 r.", "1 stycznia 2028 r.", "2028 r.", "2028 roku"})
    void acceptsPolishDateFields(String value) {
        assertTrue(BasicFieldShape.PARTIAL_DATE.fits(value, Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 sierpnia 2028", "31 sierpnia 2028 roku", "sierpień 2028", "sierpniu 2028 roku"})
    void rejectsAPolishDateFieldWhoseYearNoMarkerCloses(String value) {
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits(value, Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 sierpnia 2028 17:00 UTC", "31 sierpnia 2028 roku 17:00 UTC"})
    void rejectsAPolishMomentFieldWhoseYearNoMarkerCloses(String value) {
        assertFalse(BasicFieldShape.MOMENT.fits(value, Language.POLISH));
        assertTrue(BasicFieldShape.MOMENT.fits(value.replaceFirst(" 2028( roku)?", " 2028 r."), Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sierpień 2028 r.", "sierpniu 2028 r.", "2028", "31 sierpnia 2028 r."})
    void acceptsPolishPartialDateFields(String value) {
        assertTrue(BasicFieldShape.PARTIAL_DATE.fits(value, Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"31 sierpnia 2028 r. 17:00 UTC", "31 sierpnia 2028 r. 17:00:25Z",
            "31 sierpnia 2028 r. 17:00 Europe/Warsaw"}
    )
    void acceptsPolishDateAndTimeFields(String value) {
        assertTrue(BasicFieldShape.MOMENT.fits(value, Language.POLISH));
    }

    @Test
    void rejectsIsoAndEnglishFormsInPolishFields() {
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits("2028-08-31", Language.POLISH));
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits("2028-08", Language.POLISH));
        assertFalse(BasicFieldShape.MOMENT.fits("2028-08-31T17:00:25Z", Language.POLISH));
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits("31 August 2028", Language.POLISH));
        assertFalse(BasicFieldShape.PARTIAL_DATE.fits("31 sierpień 2028 r.", Language.POLISH));
    }

    @Test
    @SneakyThrows
    void checksAnIncludedFieldAtItsOriginalLine(@TempDir Path workspace) {
        Files.writeString(
            workspace.resolve("references.adoc"),
            """
                [[sources]]
                == Sources

                . [[notice,Exhibition Notice]]_Exhibition Notice_
                [horizontal.source-fields]
                Type:: Web page
                URL:: https://example.invalid/notice
                Accessed:: 2028-08-31
                """
        );
        Path input = workspace.resolve("dates.adoc");
        Files.writeString(input, "= Dates\n\nThe museum publishes a notice.\n\ninclude::references.adoc[]\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        List<Finding> found = new FieldSchema(repository).findings(document);
        assertEquals(1, found.size());
        assertEquals("references.adoc", found.getFirst().span().path().getFileName().toString());
        assertEquals(8, found.getFirst().span().startLine());
    }
}

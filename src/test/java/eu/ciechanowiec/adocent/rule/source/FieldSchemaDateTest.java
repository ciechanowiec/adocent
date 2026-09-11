package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FieldSchemaDateTest {

    @ParameterizedTest
    @ValueSource(strings = {"31 August 2028", "1 January 2028", "29 February 2028"})
    void acceptsFullDates(String value) {
        assertTrue(FieldShape.DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2028", "August 2028", "31 August 2028"})
    void acceptsOnlyTheAvailablePrecision(String value) {
        assertTrue(FieldShape.PARTIAL_DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2028-08-31", "August 31, 2028", "01 August 2028", "31st August 2028", "31 Aug 2028"})
    void rejectsOldOrNonconformingDates(String value) {
        assertFalse(FieldShape.DATE.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"31 August 2028 17:00", "31 August 2028 17:00:25Z", "31 August 2028 17:00 +02:00",
            "31 August 2028 17:00 Europe/Warsaw"}
    )
    void preservesTimePrecisionAndZones(String value) {
        assertTrue(FieldShape.MOMENT.fits(value, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"31 sierpnia 2028", "31 sierpnia 2028 r.", "31 sierpnia 2028 roku"})
    void acceptsPolishDateFields(String value) {
        assertTrue(FieldShape.DATE.fits(value, Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sierpień 2028", "sierpniu 2028", "2028", "31 sierpnia 2028"})
    void acceptsPolishPartialDateFields(String value) {
        assertTrue(FieldShape.PARTIAL_DATE.fits(value, Language.POLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"31 sierpnia 2028 17:00", "31 sierpnia 2028 r. 17:00:25Z", "31 sierpnia 2028 17:00 Europe/Warsaw"}
    )
    void acceptsPolishDateAndTimeFields(String value) {
        assertTrue(FieldShape.MOMENT.fits(value, Language.POLISH));
    }

    @Test
    void rejectsIsoAndEnglishFormsInPolishFields() {
        assertFalse(FieldShape.DATE.fits("2028-08-31", Language.POLISH));
        assertFalse(FieldShape.PARTIAL_DATE.fits("2028-08", Language.POLISH));
        assertFalse(FieldShape.MOMENT.fits("2028-08-31T17:00:25Z", Language.POLISH));
        assertFalse(FieldShape.DATE.fits("31 August 2028", Language.POLISH));
        assertFalse(FieldShape.DATE.fits("31 sierpień 2028", Language.POLISH));
    }

    @Test
    @SneakyThrows
    void checksAnIncludedFieldAtItsOriginalLine(@TempDir Path workspace) {
        Files.writeString(workspace.resolve("references.adoc"), """
            [[sources]]
            == Sources

            . [[notice,Exhibition Notice]]_Exhibition Notice_
            [horizontal.source-fields]
            Type:: Web page
            URL:: https://example.invalid/notice
            Accessed:: 2028-08-31
            """);
        Path input = workspace.resolve("dates.adoc");
        Files.writeString(input, "= Dates\n\nThe museum publishes a notice.\n\ninclude::references.adoc[]\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        Document document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
        List<Finding> found = new FieldSchema(repository).findings(document);
        assertEquals(1, found.size());
        assertEquals("references.adoc", found.getFirst().span().path().getFileName().toString());
        assertEquals(8, found.getFirst().span().startLine());
    }
}

package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FieldSchemaTemporalTest {

    private static final String REQUEST_DATE = "Request of";

    @ParameterizedTest
    @CsvSource(
        {
            "Contract,Concluded on", "Financial record,Date", "Correspondence,Sent on", "Minutes,Held on",
            "System output,Captured on", "Image,Captured on", "Recording,Date", "Web page,Accessed",
            "Report,Request of", "Report,Date"
        }
    )
    void acceptsKnownMonthAndYearWithoutInventingADay(String type, String field, @TempDir Path root) {
        for (Language language : List.of(Language.ENGLISH, Language.POLISH)) {
            String month = language == Language.ENGLISH ? "August 2028" : "sierpień 2028 r.";
            assertEquals(List.of(), findings(root, fields(type, field, month), language));
            assertEquals(List.of(), findings(root, fields(type, field, "2028"), language));
            assertEquals(1, findings(root, fields(type, field, "2028-08"), language).size());
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "31 August 2028 17:00|1", "31 August 2028 17:00:25|1", "August 2028|1", "2028|1",
            "unknown|0", "31 August 2028 17:00 UTC|0", "31 August 2028 17:00:25Z|0",
            "31 August 2028 17:00 +0200|0", "31 August 2028 17:00 -05:00|0",
            "31 August 2028 17:00 Europe/Warsaw|0", "31 August 2028 17:00 CET|0", "31 August 2028 17:00 UTC+02:00|0",
            "31 August 2028 17:00 GMT-0500|0"
        }
    )
    void retainsEmailTimePrecisionAndRequiresAnExplicitZone(String value, int expected, @TempDir Path root) {
        List<Finding> found = findings(root, fields("Email", "Sent on", value), Language.ENGLISH);
        assertEquals(expected, found.size());
        if (!found.isEmpty()) {
            assertEquals(9, found.getFirst().span().startLine());
            assertTrue(found.getFirst().message().contains("explicit time zone"));
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "31 sierpnia 2028 r. 17:00|1", "sierpień 2028 r.|1", "unknown|0",
            "31 sierpnia 2028 r. 17:00 UTC|0", "31 sierpnia 2028 r. 17:00:25Z|0"
        }
    )
    void appliesTheSameTimestampBoundaryInPolish(String value, int expected, @TempDir Path root) {
        assertEquals(expected, findings(root, fields("Email", "Sent on", value), Language.POLISH).size());
    }

    @ParameterizedTest
    @CsvSource({"Minutes,Held on,0", "Web page,Accessed,1", "Report,Request of,1", "Report,Date,1"})
    void preservesRequiredUnknownValuesAndOwnActRestrictions(
        String type, String field, int expected, @TempDir Path root
    ) {
        assertEquals(expected, findings(root, fields(type, field, "unknown"), Language.ENGLISH).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"30 seconds", "two hours", "about half an hour", "30 dni", "dwie godziny", "PT1.5H", "P30D"}
    )
    void acceptsExplicitRecordingUnitsAndRejectsAUnitlessMutation(String value, @TempDir Path root) {
        assertEquals(List.of(), findings(root, fields("Recording", "Duration", value), Language.ENGLISH));
        assertEquals(1, findings(root, fields("Recording", "Duration", "30"), Language.ENGLISH).size());
        assertEquals(1, findings(root, fields("Recording", "Duration", "duration: 30"), Language.ENGLISH).size());
        assertEquals(1, findings(root, fields("Recording", "Duration", "01:30"), Language.ENGLISH).size());
    }

    private static String fields(String type, String field, String value) {
        if (REQUEST_DATE.equals(field)) {
            return "Request of:: " + value + "\nBy:: email";
        }
        String prefix = "Type:: " + type + "\n";
        return "Accessed".equals(field)
            ? prefix + "URL:: https://example.invalid\nAccessed:: " + value
            : prefix + field + ":: " + value + "\nNot archived:: paper copy";
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String fields, Language language) {
        Path input = root.resolve("fields.adoc");
        Files.writeString(
            input, "= Fields\n\n[[sources]]\n== Sources\n\n. [[record,Record]]_Record_\n"
                + "[horizontal.source-fields]\n" + fields + "\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new FieldSchema(repository).findings(document);
    }
}

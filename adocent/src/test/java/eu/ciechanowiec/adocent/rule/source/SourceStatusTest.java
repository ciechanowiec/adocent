package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Standing follows one schema while contestability remains a condition the fields do not decide.
 */
class SourceStatusTest {

    private static final int DIGEST_LENGTH = 64;

    private static final String OPENING = "= Notes\n\n[[sources]]\n== Sources\n\n";

    private static final String ENTRY = ". [[record,Record]]_Record_\n[horizontal.source-fields]\nTitle:: Record\n";

    private static final String CONTRACT = "Type:: Contract\nParties:: Museum and archive\n";

    private static final String PAPER = "Not archived:: paper copy\n";

    private static final String REQUEST = "Request of:: 20 September 2026\nBy:: email\n";

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "draft", "final", "draft v3 of 15 July 2026", "final, executed 30 July 2026"})
    void admitsStatusAcrossAllFourClasses(String status, @TempDir Path root) {
        for (
            String fields : List.of(
                CONTRACT + "Status:: " + status + "\n" + PAPER,
                CONTRACT + "Status:: " + status
                    + "\nURL:: https://example.invalid/record\nAccessed:: 20 September 2026\n",
                CONTRACT + "Status:: " + status + "\nArchived as:: `.adocent/resources/sources/record.txt`\n"
                    + "SHA-256:: `+" + "a".repeat(DIGEST_LENGTH) + "+`\n",
                "Status:: " + status + "\n" + REQUEST
            )
        ) {
            SourceReading reading = reading(root, fields);
            assertEquals(List.of(), findings(reading));
            assertStatusRequired(reading);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " \t ", "released", "Draft", "finalized"})
    void rejectsInvalidStatusWithoutCallingItMissing(String value, @TempDir Path root) {
        SourceReading reading = reading(root, CONTRACT + "Status:: " + value + "\n" + PAPER);
        assertEquals(1, new FieldSchema(reading.repository()).findings(reading.parsed()).size());
        assertEquals(List.of(), new StatusRequired(reading.repository()).findings(reading.parsed()));
        assertEquals(List.of(), new TypeSchema(reading.repository()).findings(reading.parsed()));
        assertEquals(1, findings(reading(root, "Status:: " + value + "\n" + REQUEST)).size());
    }

    @Test
    void requiresContractStatusOnceAndPreservesConditionalOmission(@TempDir Path root) {
        SourceReading contract = reading(root, CONTRACT + PAPER);
        List<Finding> found = findings(contract);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("states no \"Status\""));
        assertEquals(List.of(), new TypeSchema(contract.repository()).findings(contract.parsed()));
        assertEquals(List.of(), findings(reading(root, "Type:: Report\n" + PAPER)));
        assertEquals(List.of(), findings(reading(root, "Type:: Report\nStatus:: unknown\n" + PAPER)));
        assertEquals(List.of(), findings(reading(root, REQUEST)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Type:: Report\n", "Archived as:: `.adocent/resources/sources/record.txt`\n",
            "SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`\n", PAPER}
    )
    void statusDoesNotGrantRequestsATypeOrAnotherClass(String forbidden, @TempDir Path root) {
        SourceReading valid = reading(root, "Status:: unknown\n" + REQUEST);
        assertEquals(List.of(), findings(valid));
        assertEquals(SourceClass.REQUEST, new EntrySchema(valid.entries().getFirst()).reachable().orElseThrow().kind());
        SourceReading invalid = reading(root, forbidden + "Status:: unknown\n" + REQUEST);
        assertEquals(1, findings(invalid).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {REQUEST, CONTRACT + PAPER})
    void requiresStatusBeforeClassFields(String fields, @TempDir Path root) {
        SourceReading reading = reading(root, fields + "Status:: unknown\n");
        List<Finding> found = findings(reading);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("\"Status\" is written out of order"));
    }

    @Test
    void requiresTypeFieldsBeforeStatus(@TempDir Path root) {
        SourceReading reading = reading(root, "Type:: Contract\nStatus:: unknown\nParties:: Museum\n" + PAPER);
        List<Finding> found = findings(reading);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("\"Parties\" is written out of order"));
    }

    @Test
    @SneakyThrows
    void locatesMissingStatusInTheIncludedEntry(@TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), ENTRY + CONTRACT + PAPER);
        SourceReading reading = new SourceWorkspace(root).reading(OPENING + "include::entry.adoc[]\n");
        List<Finding> found = findings(reading);
        assertEquals(1, found.size());
        assertEquals(Path.of("entry.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
    }

    private static void assertStatusRequired(SourceReading reading) {
        EntrySchema schema = new EntrySchema(reading.entries().getFirst());
        assertEquals(schema.entry().type().isPresent(), schema.required().contains(EntrySchema.STATUS));
    }

    private static SourceReading reading(Path root, String fields) {
        return new SourceWorkspace(root).reading(OPENING + ENTRY + fields);
    }

    private static List<Finding> findings(SourceReading reading) {
        return Stream.of(
            new TypeSchema(reading.repository()), new FieldSchema(reading.repository()),
            new StatusRequired(reading.repository()), new ClassSchema(reading.repository())
        ).flatMap(check -> check.findings(reading.parsed()).stream()).toList();
    }
}

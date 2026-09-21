package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Finding;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Equal source-entry values still belong to distinct expanded encounters and field runs.
 */
class SourceOccurrenceTest {

    private static final int SECOND_BY_LINE = 16;

    private static final String SOURCE = """
        = Notes

        [[sources]]
        == Sources

        include::header.adoc[]
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email

        include::header.adoc[]
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: %s
        """;

    @Test
    @SneakyThrows
    void keepsTheSecondFieldsLocationEvenWhenEntryValuesAndOriginalSpansAreEqual(@TempDir Path root) {
        Files.writeString(root.resolve("header.adoc"), ". [[record,Record]]_Record_\n");
        SourceReading reading = new SourceWorkspace(root).reading(SOURCE.formatted("email"));
        List<BibliographyEntry> entries = reading.entries();
        assertEquals(entries.getFirst(), entries.getLast());
        assertEquals(
            SECOND_BY_LINE, SourceDateFields.fields(reading.document(), entries.getLast()).getLast().line().number()
        );
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.document()));
        SourceReading changed = new SourceWorkspace(root).reading(SOURCE.formatted(""));
        List<Finding> findings = new FieldSchema(changed.repository()).findings(changed.document());
        assertEquals(1, findings.size());
        assertEquals("The \"By\" field must not be blank", findings.getFirst().message());
        assertEquals(Path.of("sources.adoc"), findings.getFirst().span().path());
        assertEquals(SECOND_BY_LINE, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
        SourceReading restored = new SourceWorkspace(root).reading(SOURCE.formatted("email"));
        assertEquals(List.of(), new FieldSchema(restored.repository()).findings(restored.document()));
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", " "})
    @SneakyThrows
    void keepsSourceSchemasActiveForNativeWhitespaceLabels(String label, @TempDir Path root) {
        Files.writeString(root.resolve("header.adoc"), ". [[record," + label + "]]_Record_\n");
        SourceReading reading = new SourceWorkspace(root).reading(SOURCE.formatted("email"));
        assertEquals(2, reading.entries().size());
        assertEquals(List.of("", ""), reading.entries().stream().map(BibliographyEntry::label).toList());
        assertEquals(List.of(), new FieldSchema(reading.repository()).findings(reading.document()));
        SourceReading changed = new SourceWorkspace(root).reading(SOURCE.formatted(""));
        List<Finding> findings = new FieldSchema(changed.repository()).findings(changed.document());
        assertEquals(1, findings.size());
        assertEquals(SECOND_BY_LINE, findings.getFirst().span().startLine());
        assertEquals("The \"By\" field must not be blank", findings.getFirst().message());
    }

    @Test
    @SneakyThrows
    void refusesAnEqualEntryFromADifferentDocumentReading(@TempDir Path root) {
        Path other = Files.createDirectory(root.resolve("other"));
        String header = ". [[record,Record]]_Record_\n";
        Files.writeString(root.resolve("header.adoc"), header);
        Files.writeString(other.resolve("header.adoc"), header);
        SourceReading reading = new SourceWorkspace(root).reading(SOURCE.formatted("email"));
        SourceReading foreign = new SourceWorkspace(other).reading(SOURCE.formatted("email"));
        BibliographyEntry entry = foreign.entries().getFirst();
        assertEquals(reading.entries().getFirst(), entry);
        IllegalArgumentException failure = assertThrows(
            IllegalArgumentException.class, () -> SourceDateFields.fields(reading.document(), entry)
        );
        assertEquals("The source entry does not belong to this document reading", failure.getMessage());
    }
}

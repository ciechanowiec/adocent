package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceClass;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Source values distinguish a declared gap from omitted information and an empty supplied field.
 */
class SourceFieldValuesTest {

    private static final String NARROW_NO_BREAK = String.valueOf((char) 0x202F);
    private static final String NO_BREAK = String.valueOf((char) 0xA0);

    private static final String OPENING = "= Notes\n\n[[sources]]\n== Sources\n\n";

    private static final String ENTRY = ". [[record,Record]]_Record_\n[horizontal.source-fields]\n";

    private static final String ACCESS = "Access";

    private static final int DIGEST_LENGTH = 64;

    private static final String SEPARATOR = ":: ";

    private static final String LINE_END = "\n";

    private static final String PAPER = "Not archived:: paper copy\n";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "Filing|Kind|Complaint", "Filing|Author|Museum", "Filing|Addressee|Regional court",
            "Legal source|Issuing body|Council", "Legal source|Identifier|Rule 1",
            "Official record|Register|Land register", "Financial record|Issuer|Museum",
            "Correspondence|Participants|Museum and archive", "Email|Sender|sender@example.invalid",
            "Email|Sent on|20 September 2026 17:00 Europe/Warsaw", "Minutes|Held on|20 September 2026",
            "Specification|System|Records platform", "Standard|Identifier|Standard 1",
            "Publication|Authors|Museum", "Ticket|Tracker|Issue tracker", "Ticket|Ticket number|1",
            "Repository|Host and path|example.invalid/records", "System output|System|Records platform",
            "Image|Depicts|Archive entrance", "Recording|Medium|Audio", "Other|Description|Paper index of records"
        }
    )
    void acceptsKnownAndUnknownRequiredValuesButRejectsBlanks(
        String type, String key, String value, @TempDir Path root
    ) {
        String fields = typed(type, key, value);
        assertEquals(List.of(), findings(root, fields));
        assertEquals(List.of(), findings(root, fields.replace(key + SEPARATOR + value, key + ":: unknown")));
        for (String blank : List.of("", "   ", "\t", " ", NO_BREAK, NARROW_NO_BREAK)) {
            List<Finding> found = findings(root, fields.replace(key + SEPARATOR + value, key + SEPARATOR + blank));
            assertEquals(1, found.size());
            assertEquals("The \"%s\" field must not be blank".formatted(key), found.getFirst().message());
        }
        List<Finding> missing = findings(root, fields.replace(key + SEPARATOR + value + LINE_END, ""));
        assertEquals(1, missing.size());
        assertTrue(missing.getFirst().message().contains("lacks the field \"" + key + "\""));
    }

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            Archived as, ARCHIVED_FILE
            SHA-256, ARCHIVED_FILE
            URL, WEB_SOURCE
            Accessed, WEB_SOURCE
            Access, WEB_SOURCE
            Request of, REQUEST
            By, REQUEST
            Not archived, NOT_ARCHIVABLE
            """
    )
    void rejectsBlankAndUnknownClassValues(String key, SourceClass kind, @TempDir Path root) {
        String fields = "Title:: Record\n" + (kind == SourceClass.REQUEST ? "" : "Type:: Report\n")
            + "Status:: unknown\n" + classified(kind);
        assertEquals(List.of(), findings(root, fields));
        int line = fields.lines().takeWhile(text -> !text.startsWith(key + "::")).toList().size() + 1;
        for (String invalid : List.of("", " \t ", NO_BREAK, NARROW_NO_BREAK, "unknown")) {
            String changed = fields.replaceFirst("(?m)^" + key + "::.*$", key + SEPARATOR + invalid);
            List<Finding> found = findings(root, changed);
            assertEquals(1, found.size());
            assertEquals(OPENING.lines().count() + ENTRY.lines().count() + line, found.getFirst().span().startLine());
            assertTrue(found.getFirst().message().contains("\"" + key + "\""));
        }
        if (!ACCESS.equals(key)) {
            assertEquals(1, findings(root, fields.replaceFirst("(?m)^" + key + "::.*\n", "")).size());
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "Report|Author|Museum", "Web page|Site|Archive", "Other|Date|20 September 2026",
            "Other|Version|3"
        }
    )
    void acceptsOmittedAndKnownOptionalValuesButRejectsEmptyAndUnknown(
        String type, String key, String value, @TempDir Path root
    ) {
        String opening = "Title:: Record\nType:: " + type + LINE_END
            + ("Other".equals(type) ? "Description:: Paper index of records\n" : "");
        assertEquals(List.of(), values(root, opening + PAPER));
        assertEquals(List.of(), values(root, opening + key + SEPARATOR + value + LINE_END + PAPER));
        for (String invalid : List.of("", " \t ", "unknown")) {
            assertEquals(1, values(root, opening + key + SEPARATOR + invalid + LINE_END + PAPER).size());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "unknown", "Paper index of records"})
    void otherNeedsNoDateOrVersionWhenNeitherIsKnown(String description, @TempDir Path root) {
        String fields = "Title:: Record\nType:: Other\nDescription:: " + description + LINE_END + PAPER;
        SourceReading reading = reading(root, fields);
        assertEquals(List.of(), new TypeSchema(reading.repository()).findings(reading.parsed()));
        assertEquals(description.isEmpty() ? 1 : 0, values(root, fields).size());
    }

    @Test
    @SneakyThrows
    void locatesBlankValuesInTheOriginalIncludedFile(@TempDir Path root) {
        Files.writeString(
            root.resolve("entry.adoc"), ENTRY + "Title:: Record\nType:: Other\nDescription:: \t\n" + PAPER
        );
        SourceReading reading = new SourceWorkspace(root).reading(OPENING + "include::entry.adoc[]\n");
        List<Finding> found = new FieldSchema(reading.repository()).findings(reading.parsed());
        assertEquals(1, found.size());
        assertEquals(Path.of("entry.adoc"), found.getFirst().span().path());
        assertEquals(5, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
    }

    private static String typed(String type, String key, String value) {
        String pair = switch (type) {
            case null -> throw new IllegalArgumentException("A source-field control needs a type");
            case "Legal source" -> "Issuing body:: Council\nIdentifier:: Rule 1\n";
            case "Email" -> "Sender:: sender@example.invalid\nSent on:: 20 September 2026 17:00 Europe/Warsaw\n";
            case "Ticket" -> "Tracker:: Issue tracker\nTicket number:: 1\n";
            case "Filing" ->
                "Kind:: Complaint\nAuthor:: Museum\nAddressee:: Regional court\nDate:: 20 September 2026\n";
            default -> key + SEPARATOR + value + LINE_END;
        };
        return "Title:: Record\nType:: " + type + LINE_END + pair + "Status:: unknown\n" + PAPER;
    }

    private static String classified(SourceClass kind) {
        return switch (kind) {
            case ARCHIVED_FILE -> "Archived as:: `.adocent/resources/sources/record.txt`\n"
                + "SHA-256:: `+" + "a".repeat(DIGEST_LENGTH) + "+`\n";
            case WEB_SOURCE -> """
                URL:: https://example.invalid/record
                Accessed:: 20 September 2026
                Access:: subscription
                """;
            case REQUEST -> "Request of:: 20 September 2026\nBy:: email\n";
            case NOT_ARCHIVABLE -> PAPER;
            case UNCLASSIFIED -> throw new IllegalArgumentException("A source-field control needs one class");
        };
    }

    private static List<Finding> findings(Path root, String fields) {
        SourceReading reading = reading(root, fields);
        return Stream.of(
            new TypeSchema(reading.repository()), new FieldSchema(reading.repository()),
            new StatusRequired(reading.repository()), new ClassSchema(reading.repository())
        ).flatMap(check -> check.findings(reading.parsed()).stream()).toList();
    }

    private static List<Finding> values(Path root, String fields) {
        SourceReading reading = reading(root, fields);
        return new FieldSchema(reading.repository()).findings(reading.parsed());
    }

    private static SourceReading reading(Path root, String fields) {
        return new SourceWorkspace(root).reading(OPENING + ENTRY + fields);
    }
}

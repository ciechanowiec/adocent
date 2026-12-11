package eu.ciechanowiec.adocent.rule.source.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What the reading the source rules share says about entries no fixture can hold.
 *
 * <p>A fixture is written for the rule it is about, so it writes the entries that rule objects to
 * and no others. What the reading does with an entry of another class, with an archive path written
 * without the marks that keep it monospaced, and with a field the entry never writes is therefore
 * asked of the reading rather than of a rule.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceReadingTest {

    private static final String OBJECTION = "The entry is objected to";

    private static final String DOCUMENT = """
        = Storage Notes

        The retention period is 90 calendar days.

        [[sources]]
        == Sources

        . [[storage-spec,Storage Specification]]_Storage Specification_
        [horizontal.source-fields]
        Archived as:: .adocent/resources/sources/storage-spec.pdf
        SHA-256:: `+0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef+`

        . [[retention-page,Retention Page]]_Retention Page_
        [horizontal.source-fields]
        URL:: https://example.invalid/retention
        Accessed:: 2024-03-12
        """;

    private static final String UNNAMED = """
        = Storage Notes

        The retention period is 90 calendar days.

        [[sources]]
        == Sources

        . [[storage-spec,Storage Specification]]_Storage Specification_
        [horizontal.source-fields]
        Archived as::
        SHA-256:: `+0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef+`
        """;

    private final Language language;

    SourceReadingTest(Language language) {
        this.language = language;
    }

    @Test
    void readsOnlyTheEntryOfTheArchivedClassAsArchived(@TempDir Path root) {
        assertEquals(
            List.of("storage-spec"),
            new SourceWorkspace(root, this.language).reading(DOCUMENT)
                .archived()
                .stream()
                .map(entry -> entry.anchor().id())
                .toList()
        );
    }

    @Test
    void readsAnArchivePathWrittenWithoutMonospaceMarksAsItStands(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(DOCUMENT);
        assertEquals(
            Optional.of(".adocent/resources/sources/storage-spec.pdf"),
            reading.named(reading.entries().getFirst())
        );
    }

    @Test
    void readsAnArchivePathLeftEmptyAsNamingNothingAtAll(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(UNNAMED);
        assertEquals(Optional.of(""), reading.named(reading.entries().getFirst()));
    }

    @Test
    void placesAFindingAboutAFieldTheEntryDoesNotWriteAtTheEntry(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(DOCUMENT);
        Finding raised = reading.found(reading.entries().getFirst(), CommonField.TITLE, OBJECTION);
        assertEquals(8, raised.span().startLine());
    }

    @Test
    void rejectsAnInvalidFilesystemPathWithoutStoppingTheReader(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(
            DOCUMENT.replace("storage-spec.pdf", "invalid\0name.pdf")
        );
        assertEquals(Optional.empty(), reading.file(reading.entries().getFirst()));
    }

    @Test
    void readsAnEntryWithoutAnArchiveFieldAsNamingNoFile(@TempDir Path root) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(DOCUMENT);
        assertEquals(Optional.empty(), reading.file(reading.entries().getLast()));
    }
}

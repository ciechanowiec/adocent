package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a container reads as when it is not a container at all.
 *
 * <p>Every office format is a compressed folder of parts, and the suffix of a file is the only thing
 * that puts a file among them, so a source named as one of those formats and written as plain text
 * can be cited. Such a source is unreadable rather than fatal: the run says the quote could not be
 * verified, which is what it says of a scan carrying no text either. No fixture reaches the reading,
 * because a generated source is always the format its name says it is, so it is read here.
 */
class OfficeTextTest {

    private static final String NAMED = "plain.docx";

    private static final String WORDING = "The retention period is 90 calendar days.";

    @Test
    @SneakyThrows
    void readsAContainerThatIsNotCompressedAsSayingNothing(@TempDir Path root) {
        Path file = root.resolve(NAMED);
        Files.writeString(file, WORDING);
        assertEquals(Optional.empty(), new OfficeText(file, ArchiveKind.WORD).read().text());
    }

    /*
     * The text a document with headings reads as is the text it read as before its sections were kept:
     * the paragraphs of the body and then the footnote joined with a space, and the pieces of an
     * open-format text joined with a space, however its headings set them apart.
     */
    @Test
    @SneakyThrows
    void readsTheSameTextWhetherOrNotADocumentHasSections(@TempDir Path root) {
        HeadedDocument document = new HeadedDocument(
            List.of(
                Map.entry("h1", "Intro"), Map.entry("p", "Alpha "), Map.entry("p", " "), Map.entry("h2", "Deep"),
                Map.entry("p", "Pay<text:span>ment</text:span> due")
            ),
            "A note."
        );
        Path word = root.resolve("headed.docx");
        Files.write(word, new HeadedDocument(document.paragraphs().subList(0, 4), "A note.").word());
        assertEquals(
            Optional.of("Intro Alpha  Deep A note."), new OfficeText(word, ArchiveKind.WORD).read().text()
        );
        Path open = root.resolve("headed.odt");
        Files.write(open, document.open());
        assertEquals(
            Optional.of("Intro Alpha  Deep Pay ment  due"),
            new OfficeText(open, ArchiveKind.OPEN_DOCUMENT).read().text()
        );
    }
}

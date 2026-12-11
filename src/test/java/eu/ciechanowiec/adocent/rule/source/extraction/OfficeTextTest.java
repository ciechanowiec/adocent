package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.rule.source.section.HeadedDocument;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
     * the paragraphs of the body and then the footnote joined with a space, and the paragraphs of an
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
            Optional.of("Intro Alpha Deep Payment due"),
            new OfficeText(open, ArchiveKind.OPEN_DOCUMENT).read().text()
        );
    }

    /*
     * A change of format and an escaped character part nothing in the text of an open-format paragraph,
     * while a space element, a tab, a line break, the end of a paragraph and the parts of a note do.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The <text:span>Act</text:span>, as amended by R&amp;D rules|The Act, as amended by R&D rules",
            "Pay<text:span>ment</text:span> is <text:span>due</text:span>.|Payment is due.",
            "<text:span>Whole</text:span>|Whole", "R&amp;D|R&D", "a&lt;b&gt;c|a<b>c",
            "Net<text:s/>terms<text:tab/>apply<text:line-break/>today|Net terms apply today",
            "One</text:p><text:p>Two|One Two", "One</text:p><text:p/><text:p>Two|One  Two",
            "Act<text:note><text:note-citation>1</text:note-citation><text:note-body><text:p>A note.</text:p>"
                + "</text:note-body></text:note> applies|Act 1  A note.   applies"
        }
    )
    @SneakyThrows
    void readsAnOpenFormatParagraphAsItIsShown(String written, String shown, @TempDir Path root) {
        Path open = root.resolve("shown.odt");
        Files.write(open, new HeadedDocument(List.of(Map.entry("p", written))).open());
        assertEquals(Optional.of(shown), new OfficeText(open, ArchiveKind.OPEN_DOCUMENT).read().text());
    }
}

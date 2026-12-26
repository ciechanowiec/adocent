package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.markup.BoundedInput;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A word-processed document, an open-format text or a slide deck built to be far larger once read
 * than on disk is read as no text rather than taking the memory of the run, whether one part or many
 * parts together run past the limit, while a part within the limit is read.
 *
 * <p>The installed baseline inflated each part whole before reading it, so such a container stopped
 * the whole run with an error no reading of a source answers.
 */
class OfficeLimitsTest {

    private static final int MEBIBYTE = 1024 * 1024;

    private static final String WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";

    private static final String TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";

    private static final String SLIDE = "http://schemas.openxmlformats.org/presentationml/2006/main";

    private static final int SLIDES = 3;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"WORD|bomb.docx|word/document.xml", "OPEN_DOCUMENT|bomb.odt|content.xml"}
    )
    void refusesAPartThatInflatesPastTheLargestPartRead(
        ArchiveKind kind, String named, String part, @TempDir Path root
    ) {
        Path file = bombed(root.resolve(named), kind, BoundedInput.LARGEST);
        IOException refused = assertThrows(IOException.class, () -> new OfficeText(file, kind).read());
        assertTrue(
            causes(refused).contains(
                "The parts read up to %s hold more than 268435456 bytes together".formatted(part)
            ),
            causes(refused)
        );
        ReadText read = new ExtractedText(file, new RecognitionCache(new ProjectRepository(root))).read();
        assertEquals(Optional.empty(), read.text());
    }

    /*
     * Each slide inflates to a little more than a third of the limit, which no part on its own runs
     * past, so it is the third slide that takes the deck past the limit the whole deck shares.
     */
    @Test
    @SneakyThrows
    void refusesPartsThatTogetherInflatePastTheLargestContainerRead(@TempDir Path root) {
        Path file = root.resolve("spread.pptx");
        try (ZipOutputStream container = new ZipOutputStream(Files.newOutputStream(file))) {
            for (int slide = 1; slide <= SLIDES; slide++) {
                slideWritten(container, slide);
            }
        }
        IOException refused = assertThrows(IOException.class, () -> new OfficeText(file, ArchiveKind.SLIDES).read());
        assertTrue(
            causes(refused).contains(
                "The parts read up to ppt/slides/slide3.xml hold more than 268435456 bytes together"
            ),
            causes(refused)
        );
    }

    @Test
    @SneakyThrows
    void readsAPartOfManyElementsHoldingNoTextWithinTheLimit(@TempDir Path root) {
        Path file = bombed(root.resolve("within.odt"), ArchiveKind.OPEN_DOCUMENT, MEBIBYTE);
        assertEquals(
            Optional.of("Start End"), new OfficeText(file, ArchiveKind.OPEN_DOCUMENT).read().text()
        );
    }

    /*
     * A container whose one text part holds a paragraph, at least the given number of bytes of
     * elements holding nothing, and another paragraph, written a mebibyte at a time so the test holds
     * only one of them.
     */
    @SneakyThrows
    private static Path bombed(Path file, ArchiveKind kind, long filled) {
        boolean word = kind == ArchiveKind.WORD;
        String opening = word
            ? "<w:document xmlns:w=\"%s\"><w:body><w:p><w:r><w:t>Start</w:t></w:r></w:p>".formatted(WORD)
            : ("<office:document-content xmlns:office=\"%s\" xmlns:text=\"%s\"><office:body><office:text>"
                + "<text:p>Start</text:p>").formatted(OFFICE, TEXT);
        String filler = word ? "<w:x/>" : "<text:span/>";
        String closing = word
            ? "<w:p><w:r><w:t>End</w:t></w:r></w:p></w:body></w:document>"
            : "<text:p>End</text:p></office:text></office:body></office:document-content>";
        try (ZipOutputStream container = new ZipOutputStream(Files.newOutputStream(file))) {
            container.putNextEntry(new ZipEntry(word ? "word/document.xml" : "content.xml"));
            written(container, opening);
            filled(container, filler, filled);
            written(container, closing);
            container.closeEntry();
        }
        return file;
    }

    @SneakyThrows
    private static void slideWritten(ZipOutputStream container, int slide) {
        container.putNextEntry(new ZipEntry("ppt/slides/slide%d.xml".formatted(slide)));
        written(container, "<p:sld xmlns:p=\"%s\"><p:cSld>".formatted(SLIDE));
        filled(container, "<p:x/>", BoundedInput.LARGEST / SLIDES + MEBIBYTE);
        written(container, "</p:cSld></p:sld>");
        container.closeEntry();
    }

    @SneakyThrows
    private static void filled(OutputStream container, String filler, long filled) {
        byte[] chunk = filler.repeat(MEBIBYTE / filler.length()).getBytes(StandardCharsets.US_ASCII);
        for (long inflated = 0; inflated < filled; inflated += chunk.length) {
            container.write(chunk);
        }
    }

    @SneakyThrows
    private static void written(OutputStream container, String text) {
        container.write(text.getBytes(StandardCharsets.UTF_8));
    }

    /*
     * The messages of a failure and of every failure it was caused by, one after another.
     */
    private static String causes(Throwable failure) {
        return Stream.iterate(failure, Objects::nonNull, Throwable::getCause)
            .map(Throwable::getMessage)
            .map(String::valueOf)
            .collect(Collectors.joining(System.lineSeparator()));
    }
}

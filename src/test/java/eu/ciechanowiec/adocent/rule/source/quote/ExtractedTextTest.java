package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.extraction.ArchiveState;
import eu.ciechanowiec.adocent.rule.source.extraction.ExtractedText;
import eu.ciechanowiec.adocent.rule.source.extraction.ReadText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Slide archives read directly from their text parts, including when an earlier reading or an
 * unrelated recognition-cache entry could otherwise hide their current wording.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ExtractedTextTest {

    private static final String SOURCE = "source.pptx";

    private static final Path ARCHIVE = Path.of(".adocent", "resources", "sources");

    private static final String FIRST = "first";

    private static final String OTHER = "other";

    private static final String NOTES = "speaker notes";

    private static final String MEDIA = "unrelated media";

    private static final String CACHED = "An unrelated recognition result.";

    private static final String MALFORMED = "This is not a slide archive.";

    private static final String PARAGRAPH = """
        <root xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
        <a:p><a:r><a:t>%s</a:t></a:r></a:p>
        </root>
        """;

    private static final String DOCUMENT = """
        = Notes

        First claim.footnote:first[<<copy>>, slide 1: "+first+".]
        Second claim.footnote:second[<<copy>>, slide 1: "+first+".]
        Wrong claim.footnote:third[<<copy>>, slide 1: "+missing wording+".]

        [[sources]]
        == Sources

        . [[copy,Source Copy]]_Source Copy_
        [horizontal.source-fields]
        Title:: Source copy
        Type:: System output
        System:: Test fixture
        Archived as:: `.adocent/resources/sources/source.pptx`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    private final Language language;

    ExtractedTextTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"source.pptx", "source.PPTX"})
    void extractsOnlySlideAndPresenterNoteText(String name, @TempDir Path root) {
        Path file = written(root, name);
        ReadText read = new ExtractedText(file, cache(root)).read();
        assertEquals(Optional.of("%s %s".formatted(NOTES, FIRST)), read.text());
        assertFalse(read.recognized());
    }

    @Test
    void readsSlidesRatherThanAnUnrelatedRecognitionCacheEntry(@TempDir Path root) {
        Path file = written(root, SOURCE);
        RecognitionCache cache = cache(root);
        cache.remember(ArchiveState.of(file), ReadText.recognized(Optional.of(RecognizedText.kept(CACHED))));
        ReadText read = new ExtractedText(file, cache).read();
        assertEquals(Optional.of("%s %s".formatted(NOTES, FIRST)), read.text());
        assertFalse(read.recognized());
    }

    @Test
    @SneakyThrows
    void readsChangedSlidesDespiteUnchangedSizeAndModificationTime(@TempDir Path root) {
        Path file = written(root, SOURCE);
        RecognitionCache cache = cache(root);
        ReadText before = new ExtractedText(file, cache).read();
        assertEquals(Optional.of("%s %s".formatted(NOTES, FIRST)), before.text());
        long size = Files.size(file);
        FileTime timestamp = Files.getLastModifiedTime(file);
        slides(file, OTHER);
        Files.setLastModifiedTime(file, timestamp);
        assertEquals(size, Files.size(file));
        assertEquals(timestamp, Files.getLastModifiedTime(file));
        assertEquals(
            Optional.of("%s %s".formatted(NOTES, OTHER)), new ExtractedText(file, cache).read().text()
        );
    }

    @Test
    void distinguishesRepeatedValidQuotesFromAnAbsentQuote(@TempDir Path root) {
        written(root, SOURCE);
        List<QuoteOutcome> outcomes = new QuoteEvidence(new SourceWorkspace(root, this.language).reading(DOCUMENT))
            .checks().stream().map(QuoteCheck::outcome).toList();
        assertEquals(List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.MISSING), outcomes);
    }

    @Test
    @SneakyThrows
    void readsAnArchiveReplacedWithMalformedBytesAsUnreadable(@TempDir Path root) {
        Path file = written(root, SOURCE);
        RecognitionCache cache = cache(root);
        new ExtractedText(file, cache).read();
        Files.writeString(file, MALFORMED);
        assertTrue(new ExtractedText(file, cache).read().text().isEmpty());
    }

    @Test
    @SneakyThrows
    void readsADeletedArchiveAsUnreadable(@TempDir Path root) {
        Path file = written(root, SOURCE);
        RecognitionCache cache = cache(root);
        new ExtractedText(file, cache).read();
        Files.delete(file);
        assertTrue(new ExtractedText(file, cache).read().text().isEmpty());
    }

    private static RecognitionCache cache(Path root) {
        return new RecognitionCache(new ProjectRepository(root));
    }

    @SneakyThrows
    private static Path written(Path root, String name) {
        Path file = root.resolve(ARCHIVE).resolve(name);
        Files.createDirectories(file.getParent());
        slides(file, FIRST);
        return file;
    }

    @SneakyThrows
    private static void slides(Path file, String text) {
        try (
            OutputStream output = Files.newOutputStream(file);
            ZipOutputStream archive = new ZipOutputStream(output)
        ) {
            part(archive, "ppt/slides/slide1.xml", PARAGRAPH.formatted(text));
            part(archive, "ppt/notesSlides/notesSlide1.xml", PARAGRAPH.formatted(NOTES));
            part(archive, "ppt/media/image.png", MEDIA);
        }
    }

    /*
     * Stored entries keep the archive's size fixed when equal-length wording changes, so the
     * replacement test proves that file metadata cannot hide changed source text.
     */
    @SneakyThrows
    private static void part(ZipOutputStream archive, String name, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        CRC32 checksum = new CRC32();
        checksum.update(bytes);
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(bytes.length);
        entry.setCrc(checksum.getValue());
        entry.setTime(0L);
        archive.putNextEntry(entry);
        archive.write(bytes);
        archive.closeEntry();
    }
}

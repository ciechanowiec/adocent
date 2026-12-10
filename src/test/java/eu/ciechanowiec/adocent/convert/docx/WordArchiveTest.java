package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An archive is moved into the place of its target only once complete, and dated at a fixed moment.
 */
class WordArchiveTest {

    @Test
    @SneakyThrows
    void writesThePartsInOrderDatedAtTheFixedMoment(@TempDir Path root) {
        Path target = root.resolve("out.docx");
        new WordArchive(parts()).writtenTo(target);
        WrittenDocx written = WrittenDocx.read(target);
        assertEquals(List.of("b.xml", "a.xml"), written.names());
        try (ZipFile archive = new ZipFile(target.toFile())) {
            assertEquals(
                "1980-01-01T00:00", archive.getEntry("a.xml").getTimeLocal().toString()
            );
        }
    }

    @Test
    @SneakyThrows
    void leavesNoStagedArchiveBehindWhenTheTargetCannotBeReplaced(@TempDir Path root) {
        Path target = Files.createDirectories(root.resolve("out.docx"));
        Files.writeString(target.resolve("kept"), "kept");
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> new WordArchive(parts()).writtenTo(target)
        );
        assertEquals("The DOCX %s cannot be written".formatted(target), refusal.getMessage());
        try (Stream<Path> files = Files.list(root)) {
            assertEquals(List.of(target), files.toList());
        }
    }

    @Test
    void refusesATargetWhoseDirectoryIsMissing(@TempDir Path root) {
        Path target = root.resolve("missing").resolve("out.docx");
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> new WordArchive(parts()).writtenTo(target)
        );
        assertEquals("The DOCX %s cannot be staged".formatted(target), refusal.getMessage());
    }

    private static SequencedMap<String, byte[]> parts() {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        parts.put("b.xml", "<b/>".getBytes(StandardCharsets.UTF_8));
        parts.put("a.xml", "<a/>".getBytes(StandardCharsets.UTF_8));
        return parts;
    }
}

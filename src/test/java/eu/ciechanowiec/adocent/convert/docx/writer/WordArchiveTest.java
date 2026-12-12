package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.part.WordArchive;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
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
        assertTrue(
            String.valueOf(refusal.getMessage()).matches(
                Pattern.quote("The DOCX %s cannot be written: ".formatted(target)) + "\\S.*"
            ),
            refusal.getMessage()
        );
        try (Stream<Path> files = Files.list(root)) {
            assertEquals(List.of(target), files.toList());
        }
    }

    @Test
    @SneakyThrows
    void leavesNoStagedArchiveBehindWhenAPartCannotBeNamedInTheArchive(@TempDir Path root) {
        SequencedMap<String, byte[]> parts = parts();
        parts.put("a".repeat(Character.MAX_VALUE + 1), new byte[0]);
        Path target = root.resolve("out.docx");
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> new WordArchive(parts).writtenTo(target)
        );
        assertEquals("The DOCX %s cannot be written: entry name too long".formatted(target), refusal.getMessage());
        try (Stream<Path> files = Files.list(root)) {
            assertEquals(List.of(), files.toList());
        }
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    @SneakyThrows
    void givesTheArchiveThePermissionsOfAnyNewFileOfItsDirectory(@TempDir Path root) {
        Path target = root.resolve("out.docx");
        new WordArchive(parts()).writtenTo(target);
        Path fresh = Files.createFile(root.resolve("fresh.pdf"));
        assertEquals(Files.getPosixFilePermissions(fresh), Files.getPosixFilePermissions(target));
    }

    @Test
    void refusesATargetWhoseDirectoryIsMissing(@TempDir Path root) {
        Path target = root.resolve("missing").resolve("out.docx");
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> new WordArchive(parts()).writtenTo(target)
        );
        assertEquals("The DOCX %s cannot be staged: NoSuchFileException".formatted(target), refusal.getMessage());
    }

    private static SequencedMap<String, byte[]> parts() {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        parts.put("b.xml", "<b/>".getBytes(StandardCharsets.UTF_8));
        parts.put("a.xml", "<a/>".getBytes(StandardCharsets.UTF_8));
        return parts;
    }
}

package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The text of a file an expansion reads, and the stop a file that is not UTF-8 text makes.
 */
class IncludedTextTest {

    @Test
    @SneakyThrows
    void readsEveryLineOfAFile(@TempDir Path workspace) {
        Path file = Files.writeString(workspace.resolve("chapter.adoc"), "first\nsecond\n");
        assertEquals(List.of("first", "second"), new IncludedText(file).lines());
    }

    /*
     * A byte that begins no UTF-8 sequence cannot be read as text, and the run stops naming the file
     * rather than reading what it can and passing over the rest.
     */
    @Test
    @SneakyThrows
    void stopsTheRunOnAFileThatIsNotUtf8Text(@TempDir Path workspace) {
        Path file = Files.write(workspace.resolve("binary.adoc"), new byte[] {-1});
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> new IncludedText(file).lines());
        assertEquals("The file %s cannot be read as UTF-8 text".formatted(file), stopped.getMessage());
    }
}

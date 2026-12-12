package eu.ciechanowiec.adocent.convert.docx.wordml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What reading a DOCX does about a file that is not one.
 *
 * <p>Everything a DOCX conversion reads back it has just written itself or has just had a writer
 * write for it, so a file that does not open as an archive says that step produced something else
 * entirely. Saying so by name beats the failure of a zip library, which names the reader rather than
 * the file.
 */
class DocxArchiveTest {

    @Test
    @SneakyThrows
    void refusesAFileThatDoesNotOpenAsAnArchive(@TempDir Path root) {
        Path written = Files.writeString(root.resolve("rendered.docx"), "whatever a writer wrote");
        assertEquals(
            "The file %s is not a readable DOCX archive".formatted(written),
            assertThrows(FailedRunException.class, () -> DocxArchive.read(written)).getMessage()
        );
    }
}

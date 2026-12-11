package eu.ciechanowiec.adocent.document.expansion;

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
 * The text of a file an expansion reads, and the stop a file that cannot be read makes.
 */
class IncludedTextTest {

    private static final String BYTE_ORDER_MARK = Character.toString(0xFEFF);

    @Test
    @SneakyThrows
    void readsEveryLineOfAFile(@TempDir Path workspace) {
        Path file = Files.writeString(workspace.resolve("chapter.adoc"), "first\nsecond\n");
        assertEquals(List.of("first", "second"), new IncludedText(file).lines());
    }

    /*
     * A byte order mark opening the file marks its encoding rather than writing text, so the first line
     * is read without it. A mark standing anywhere else is text the author wrote, and it stays for the
     * checks to report.
     */
    @Test
    @SneakyThrows
    void takesOffOnlyTheByteOrderMarkOpeningTheFile(@TempDir Path workspace) {
        Path file = Files.writeString(
            workspace.resolve("chapter.adoc"), BYTE_ORDER_MARK + "== Chapter\n" + BYTE_ORDER_MARK + "second\n"
        );
        assertEquals(List.of("== Chapter", BYTE_ORDER_MARK + "second"), new IncludedText(file).lines());
    }

    @Test
    @SneakyThrows
    void readsAnEmptyFileAsNoLines(@TempDir Path workspace) {
        Path file = Files.writeString(workspace.resolve("empty.adoc"), "");
        assertEquals(List.of(), new IncludedText(file).lines());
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
        assertEquals(
            "The file %s is not UTF-8 text. Save it with UTF-8 encoding".formatted(file), stopped.getMessage()
        );
    }

    /*
     * A file that is not there is named as missing rather than as unreadable text, because the fix it
     * asks for is a path, not an encoding.
     */
    @Test
    void namesAMissingFileAsMissing(@TempDir Path workspace) {
        Path file = workspace.resolve("absent.adoc");
        FailedRunException stopped = assertThrows(FailedRunException.class, () -> new IncludedText(file).lines());
        assertEquals("The file %s does not exist".formatted(file), stopped.getMessage());
    }
}

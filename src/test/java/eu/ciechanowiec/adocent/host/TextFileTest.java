package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * Each way a file fails to be read is told as itself, because each asks the author for a different
 * fix: a path or an encoding. A file the account may not read is left unread here, because a run as
 * the superuser reads every file.
 */
class TextFileTest {

    private static final String KIND = "file";

    /*
     * The byte ISO 8859-1 writes for e with an acute accent, which begins no UTF-8 sequence on its own.
     */
    private static final byte LATIN_E_WITH_ACUTE = (byte) 0xE9;

    @Test
    @SneakyThrows
    void readsTheLinesAndTheTextOfAFile(@TempDir Path workspace) {
        Path file = Files.writeString(workspace.resolve("chapter.adoc"), "first\nsecond\n");
        assertEquals(List.of("first", "second"), new TextFile(KIND, file).lines());
        assertEquals("first\nsecond\n", new TextFile(KIND, file).text());
    }

    @Test
    void namesAMissingFileAsMissing(@TempDir Path workspace) {
        Path file = workspace.resolve("absent.adoc");
        assertEquals("The file %s does not exist".formatted(file), failure(new TextFile(KIND, file)));
    }

    @Test
    @SneakyThrows
    void namesAFileThatIsNotUtf8AsSuch(@TempDir Path workspace) {
        Path file = Files.write(workspace.resolve("latin.adoc"), new byte[] {'a', LATIN_E_WITH_ACUTE});
        assertEquals(
            "The vocabulary file %s is not UTF-8 text. Save it with UTF-8 encoding".formatted(file),
            failure(new TextFile("vocabulary file", file))
        );
    }

    @Test
    @SneakyThrows
    void namesAnyOtherFailureWithWhatTheFileSystemSaid(@TempDir Path workspace) {
        Path directory = Files.createDirectory(workspace.resolve("chapters"));
        String diagnostic = failure(new TextFile(KIND, directory));
        assertTrue(diagnostic.startsWith("The file %s cannot be read: ".formatted(directory)), diagnostic);
    }

    private static String failure(TextFile file) {
        return Optional.ofNullable(assertThrows(FailedRunException.class, file::lines).getMessage()).orElse("");
    }
}

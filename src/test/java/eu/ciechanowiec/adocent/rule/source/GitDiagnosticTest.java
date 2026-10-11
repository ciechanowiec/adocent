package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitDiagnosticTest {

    private static final byte INVALID_UTF8 = (byte) 0xFF;

    @Test
    @SneakyThrows
    void joinsDiagnosticLinesWithoutAddingATrailingSpace(@TempDir Path workspace) {
        Path file = workspace.resolve("stderr.txt");
        Files.writeString(file, "first line\r\nsecond line\n");
        assertEquals("first line second line", new GitDiagnostic(file).text());
    }

    @Test
    @SneakyThrows
    void retainsADiagnosticWhoseBytesAreNotValidUtf8(@TempDir Path workspace) {
        Path file = workspace.resolve("stderr.txt");
        Files.write(file, new byte[] {INVALID_UTF8});
        assertEquals(StandardCharsets.UTF_8.newDecoder().replacement(), new GitDiagnostic(file).text());
    }
}

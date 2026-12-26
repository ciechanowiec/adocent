package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GitDiagnosticTest {

    private static final byte INVALID_UTF8 = (byte) 0xFF;

    @Test
    void joinsDiagnosticLinesWithoutAddingATrailingSpace() {
        ByteBuffer said = StandardCharsets.UTF_8.encode("first line\r\nsecond line\n");
        assertEquals("first line second line", new GitDiagnostic(said).text());
    }

    @Test
    void retainsADiagnosticWhoseBytesAreNotValidUtf8() {
        ByteBuffer said = ByteBuffer.wrap(new byte[] {INVALID_UTF8});
        assertEquals(StandardCharsets.UTF_8.newDecoder().replacement(), new GitDiagnostic(said).text());
    }
}

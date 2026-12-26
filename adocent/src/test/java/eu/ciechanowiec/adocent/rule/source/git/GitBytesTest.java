package eu.ciechanowiec.adocent.rule.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Only text differing exclusively in CRLF pairs receives a line-ending repair.
 */
class GitBytesTest {

    private static final int BYTE_ORDER_MARK = 0xFEFF;

    @ParameterizedTest
    @ValueSource(strings = {"source.txt", "message.eml", "page.html", "notes.adoc"})
    @SneakyThrows
    void recognizesMixedEndingsWithoutChangingAnyOtherByte(String name, @TempDir Path root) {
        Path file = root.resolve(name);
        String content = Character.toString(BYTE_ORDER_MARK) + "źródło\r\nsecond\nlast";
        Files.writeString(file, content);
        assertEquals(
            GitBytes.LINE_ENDINGS,
            GitBytes.of(file, content.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"source.pdf", "source.docx", "source.xlsx", "source.png"})
    @SneakyThrows
    void neverSuggestsTextConversionForAKnownBinaryFormat(String name, @TempDir Path root) {
        Path file = root.resolve(name);
        Files.writeString(file, "same\r\n");
        assertEquals(GitBytes.DIFFERENT, GitBytes.of(file, "same\n".getBytes(StandardCharsets.UTF_8)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "same|same|SAME", "same\\r\\n|same\\r\\n|SAME", "same\\n|same\\n|SAME",
            "same\\r\\n|other\\n|DIFFERENT", "same\\r\\n|same|DIFFERENT",
            "same\\n|same\\r\\n|DIFFERENT", "same\\r|same\\n|DIFFERENT",
            "same\\0\\r\\n|same\\0\\n|DIFFERENT", "same\\r\\nlast\\r|same\\nlast\\r|DIFFERENT",
            "same\\r\\nlast|same\\r\\nlast\\n|DIFFERENT"
        }
    )
    @SneakyThrows
    void preservesEqualityAndOtherDifferences(String working, String committed, GitBytes expected, @TempDir Path root) {
        Path file = root.resolve("source.txt");
        Files.write(file, bytes(working));
        assertEquals(expected, GitBytes.of(file, bytes(committed)));
    }

    @Test
    @SneakyThrows
    void leavesMissingAndNonregularPathsUnpinned(@TempDir Path root) {
        assertEquals(GitBytes.DIFFERENT, GitBytes.of(root.resolve("missing.txt"), new byte[0]));
        assertEquals(GitBytes.DIFFERENT, GitBytes.of(root, new byte[0]));
    }

    private static byte[] bytes(String text) {
        return text.replace("\\r", "\r").replace("\\n", "\n").replace("\\0", "\0")
            .getBytes(StandardCharsets.UTF_8);
    }
}

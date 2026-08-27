package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a container reads as when it is not a container at all.
 *
 * <p>Every office format is a compressed folder of parts, and the suffix of a file is the only thing
 * that puts a file among them, so a source named as one of those formats and written as plain text
 * can be cited. Such a source is unreadable rather than fatal: the run says the quote could not be
 * verified, which is what it says of a scan carrying no text either. No fixture reaches the reading,
 * because a generated source is always the format its name says it is, so it is read here.
 */
class OfficeTextTest {

    private static final String NOTHING = "";

    private static final String NAMED = "plain.docx";

    private static final String WORDING = "The retention period is 90 calendar days.";

    @Test
    @SneakyThrows
    void readsAContainerThatIsNotCompressedAsSayingNothing(@TempDir Path root) {
        Path file = root.resolve(NAMED);
        Files.writeString(file, WORDING);
        assertEquals(NOTHING, new OfficeText(file, ArchiveKind.WORD).read());
    }
}

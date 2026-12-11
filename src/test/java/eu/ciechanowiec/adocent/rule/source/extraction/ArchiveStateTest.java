package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.rule.source.entry.ArchiveWorkspace;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What an archived file reads as when there is no file to read the state of, and when its bytes
 * change under an unchanged name.
 *
 * <p>The state is what the text of a source is remembered under, so a file that cannot be asked its
 * bytes still has to have one state and the same state every time it is asked, and a file written
 * over in place has to read as another state even when its size and its moment of writing stay the
 * same. Neither can be seen through a rule, so both are read here instead.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ArchiveStateTest {

    private static final long UNREADABLE = -1;

    private static final String UNDIGESTED = "";

    private static final String ABSENT = "absent.pdf";

    private static final String PRESENT = "present.txt";

    private static final String FIRST = "first";

    private static final String OTHER = "other";

    private final Language language;

    ArchiveStateTest(Language language) {
        this.language = language;
    }

    @Test
    void readsAFileThatIsNotThereAsSizedAndDigestedUnreadable(@TempDir Path root) {
        Path file = root.resolve(ABSENT);
        assertEquals(new ArchiveState(file.toString(), UNREADABLE, UNDIGESTED), ArchiveState.of(file));
    }

    @Test
    @SneakyThrows
    void refusesBytesRemovedAfterPathValidation(@TempDir Path root) {
        ArchiveWorkspace workspace = new ArchiveWorkspace(root);
        workspace.archive(ArchiveWorkspace.ARCHIVE, new byte[0]);
        SourceReading reading = workspace.reading(
            ArchiveWorkspace.entry("record", ArchiveWorkspace.ARCHIVE, ArchiveWorkspace.EMPTY_DIGEST),
            this.language
        );
        Path validated = reading.file(reading.entries().getFirst()).orElseThrow();
        Files.delete(validated);
        FailedRunException failure = assertThrows(FailedRunException.class, () -> ArchiveState.required(validated));
        assertTrue(String.valueOf(failure.getMessage()).contains("cannot be hashed as SHA-256"));
        assertEquals(UNDIGESTED, ArchiveState.of(validated).digest());
    }

    @Test
    @SneakyThrows
    void readsAFileWrittenOverInPlaceAsAnotherState(@TempDir Path root) {
        Path file = root.resolve(PRESENT);
        Files.writeString(file, FIRST);
        FileTime written = Files.getLastModifiedTime(file);
        ArchiveState before = ArchiveState.of(file);
        Files.writeString(file, OTHER);
        Files.setLastModifiedTime(file, written);
        assertNotEquals(before, ArchiveState.of(file));
    }
}

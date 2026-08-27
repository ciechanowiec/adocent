package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What an archived file reads as when there is no file to read the state of.
 *
 * <p>The state is what the text of a source is remembered under, so a file that cannot be asked its
 * size still has to have one state and the same state every time it is asked. A rule reaching a path
 * that nothing stands at reads no text either way, so the answer cannot be seen through a rule and is
 * read here instead.
 */
class ArchiveStateTest {

    private static final long UNREADABLE = -1;

    private static final String ABSENT = "absent.pdf";

    @Test
    void readsAFileThatIsNotThereAsSizedAndDatedUnreadable(@TempDir Path root) {
        Path file = root.resolve(ABSENT);
        assertEquals(
            new ArchiveState(file.toString(), UNREADABLE, UNREADABLE), ArchiveState.of(file)
        );
    }
}

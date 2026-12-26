package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * A path is written the way the author reads it from where they stand: relative inside the directory
 * the run was started in, and in full anywhere else.
 */
class ShownPathTest {

    private static final String PROJECT = "project";

    private static final String OTHER = "other.adoc";

    @Test
    void writesAPathInsideTheDirectoryRelativeToIt(@TempDir Path workspace) {
        Path directory = workspace.resolve(PROJECT);
        ShownPath shown = new ShownPath(directory);
        assertEquals(Path.of("docs", "README.adoc").toString(), shown.of(directory.resolve("docs/README.adoc")));
        assertEquals("README.adoc", shown.of(Path.of("README.adoc")));
    }

    @Test
    void writesAPathOutsideTheDirectoryInFull(@TempDir Path workspace) {
        ShownPath shown = new ShownPath(workspace.resolve(PROJECT));
        Path other = workspace.resolve(OTHER);
        assertEquals(other.toString(), shown.of(other));
        assertEquals(other.toString(), shown.of(Path.of("..", OTHER)));
    }

    @Test
    void writesTheDirectoryItselfInFull(@TempDir Path workspace) {
        Path directory = workspace.resolve(PROJECT);
        assertEquals(directory.toString(), new ShownPath(directory).of(directory));
    }
}

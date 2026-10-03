package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ControlledFilesTest {

    private static final String SCHEMA = ".adocent/adocent.schema.json";

    @Test
    @SneakyThrows
    void passesRightAfterInitialization(@TempDir Path workspace) {
        initialized(workspace);
        assertDoesNotThrow(() -> new ControlledFiles(workspace).verified());
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnAChangedControlledFile(@TempDir Path workspace) {
        initialized(workspace);
        Files.writeString(workspace.resolve(SCHEMA), "{}\n");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ControlledFiles(workspace).verified()
        );
        String diagnostic = String.valueOf(failure.getMessage());
        assertTrue(diagnostic.contains(SCHEMA));
        assertTrue(diagnostic.contains("Run 'adocent init'"));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnAMissingControlledFile(@TempDir Path workspace) {
        initialized(workspace);
        Files.delete(workspace.resolve(SCHEMA));
        assertThrows(FailedRunException.class, () -> new ControlledFiles(workspace).verified());
    }

    @Test
    @SneakyThrows
    void stopsTheRunOutsideAGitRepository(@TempDir Path workspace) {
        assertThrows(FailedRunException.class, () -> new ControlledFiles(workspace).verified());
    }

    @SneakyThrows
    private static void initialized(Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        new Initialization(workspace, IsolatedAccount.configured()).performed();
    }
}

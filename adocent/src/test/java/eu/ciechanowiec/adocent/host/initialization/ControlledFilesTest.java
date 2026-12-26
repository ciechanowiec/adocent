package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ControlledFilesTest {

    private static final String GUIDELINE = "README-guideline-writing.adoc";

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
        Files.writeString(workspace.resolve(GUIDELINE), "{}\n");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new ControlledFiles(workspace).verified()
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains(GUIDELINE));
        assertTrue(diagnostic.contains("Run 'adocent init'"));
    }

    @Test
    @SneakyThrows
    void stopsTheRunOnAMissingControlledFile(@TempDir Path workspace) {
        initialized(workspace);
        Files.delete(workspace.resolve(GUIDELINE));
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

package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoreGuarantee;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoredPaths;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * An initialization run in a directory below the top of a Git repository sets that directory up as a
 * project of its own, and leaves the rest of the repository as it was.
 */
class NestedProjectInitializationTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String IGNORE_FILE = ".gitignore";

    private static final String README = "README.adoc";

    private static final String ADOCENT = ".adocent";

    @Test
    @SneakyThrows
    void writesEveryProjectFileIntoTheDirectoryAndNoneAboveIt(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Synchronization synchronization = initialized(nested);
        ProjectLayout layout = new ProjectLayout();
        Stream.of(
            layout.controlledFiles(), layout.initializedFiles(), layout.templateFiles(), layout.guardedFiles()
        ).flatMap(List::stream)
            .forEach(relative -> assertTrue(Files.isRegularFile(nested.resolve(relative)), relative));
        assertEquals(nested, synchronization.root());
        assertEquals(Optional.empty(), synchronization.enclosing());
        try (Stream<Path> entries = Files.list(workspace)) {
            assertEquals(
                List.of(".git", "docs"), entries.map(Path::getFileName).map(Path::toString).sorted().toList()
            );
        }
        assertDoesNotThrow(() -> new ControlledFiles(nested).verified());
        assertDoesNotThrow(() -> ignored(nested).verified());
    }

    @Test
    @SneakyThrows
    void stagesAndCommitsNothing(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(workspace.resolve("notes.txt"), "notes\n");
        assertEquals(Optional.empty(), initialized(nested).commit());
        assertEquals("", ACCOUNT.git().answer(workspace, List.of("ls-files")).output());
    }

    @Test
    @SneakyThrows
    void keepsAnExistingReadme(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(nested.resolve(README), "= Mine\n");
        initialized(nested);
        assertEquals("= Mine\n", Files.readString(nested.resolve(README)));
    }

    @Test
    void namesTheProjectAroundItOnlyWhenSettingTheNewOneUp(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        initialized(workspace);
        assertEquals(Optional.of(workspace), initialized(nested).enclosing());
        assertEquals(Optional.empty(), initialized(nested).enclosing());
    }

    @Test
    @SneakyThrows
    void overridesALineAboveTheProjectThatReincludesAPath(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(workspace.resolve(IGNORE_FILE), "!README.pdf\n");
        Files.writeString(nested.resolve(IGNORE_FILE), "notes/\n");
        initialized(nested);
        assertEquals("!README.pdf\n", Files.readString(workspace.resolve(IGNORE_FILE)));
        assertTrue(Files.readString(nested.resolve(IGNORE_FILE)).contains("README*.pdf\n"));
        assertDoesNotThrow(() -> ignored(nested).verified());
    }

    @Test
    @SneakyThrows
    void countsAFileAboveTheProjectForThePatternsThatReachBelowIt(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(workspace.resolve(IGNORE_FILE), IgnoreGuarantee.carried().written());
        List<String> unmet = ignored(nested).unmet().stream().map(entry -> entry.pattern().pattern()).toList();
        assertFalse(unmet.contains("*.pem"), unmet.toString());
        assertTrue(unmet.contains(".idea/*"), unmet.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"docs/", "docs/*", "*.adoc"})
    @SneakyThrows
    void refusesADirectoryWhoseDocumentsAFileAboveIgnores(String pattern, @TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(workspace.resolve(IGNORE_FILE), "build/\n" + pattern + "\n");
        FailedRunException failure = assertThrows(FailedRunException.class, () -> initialized(nested));
        assertTrue(
            String.valueOf(failure.getMessage()).startsWith("The line 2 of .gitignore keeps Git from tracking"),
            failure.getMessage()
        );
        assertFalse(Files.exists(nested.resolve(ADOCENT)));
    }

    @Test
    @SneakyThrows
    void acceptsADirectoryWhoseOwnFileIgnoresTheDocument(@TempDir Path workspace) {
        Path nested = nestedIn(workspace);
        Files.writeString(nested.resolve(IGNORE_FILE), "README.adoc\n");
        assertDoesNotThrow(() -> initialized(nested));
    }

    @ParameterizedTest
    @ValueSource(strings = {".git/hooks", "docs/.adocent/resources/visuals"})
    @SneakyThrows
    void refusesADirectoryGitOrAProjectKeepsForItself(String relative, @TempDir Path workspace) {
        initialized(nestedIn(workspace));
        Path reserved = Files.createDirectories(workspace.resolve(relative));
        FailedRunException failure = assertThrows(FailedRunException.class, () -> initialized(reserved));
        assertTrue(String.valueOf(failure.getMessage()).contains("keeps for itself"), failure.getMessage());
        assertFalse(Files.exists(reserved.resolve(ADOCENT)));
    }

    @SneakyThrows
    private static Path nestedIn(Path workspace) {
        new GitCommand(workspace).said("init", "--quiet");
        return Files.createDirectory(workspace.resolve("docs"));
    }

    private static Synchronization initialized(Path directory) {
        return new Initialization(directory, ACCOUNT).performed();
    }

    private static IgnoredPaths ignored(Path directory) {
        return new IgnoredPaths(new ProjectRepository(directory), ACCOUNT.git());
    }
}

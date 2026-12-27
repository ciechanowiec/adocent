package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * Which files decide over the settings of a project: those from the top of its Git repository down to the
 * file asked about, as they stand in the working tree, and none that belongs to somebody else.
 */
class GuardedSettingsReachTest {

    private static final String ATTRIBUTES = ".gitattributes";

    private static final String NESTED = "docs";

    private static final String EDITOR = ".editorconfig";

    private static final String OWN_ATTRIBUTES = "* text=auto eol=lf\n*.pdf binary\n";

    private static final String OWN_EDITOR_SETTINGS = """
        [*]
        end_of_line = LF
        insert_final_newline = true
        charset = utf-8
        trim_trailing_whitespace = true
        indent_style = space
        indent_size = 4
        max_line_length = 120
        [*.{yaml,yml,json}]
        indent_size = 2
        [*.md]
        max_line_length = off
        [Makefile]
        indent_style = tab
        [*.java]
        indent_size = 8
        max_line_length = 200
        """;

    /*
     * Git reads a deleted file from its index, where the next clone will not find it.
     */
    @Test
    @SneakyThrows
    void missesADeletedAttributesFileGitStillTracks(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        GuardedProject.ACCOUNT.git().required(workspace, "Staging failed", List.of("add", "--all"));
        Files.delete(workspace.resolve(ATTRIBUTES));
        assertThrows(FailedRunException.class, () -> GuardedProject.at(workspace).verified());
        assertEquals(
            Synchronization.Change.CREATED, GuardedProject.change(
                GuardedProject.initialized(workspace), workspace.resolve(ATTRIBUTES)
            )
        );
    }

    @Test
    @SneakyThrows
    void passesOverADeletedAttributesFileThatDecidedOtherwise(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Path deciding = Files.createDirectory(workspace.resolve(NESTED)).resolve(ATTRIBUTES);
        Files.writeString(deciding, "* eol=crlf\n");
        GuardedProject.ACCOUNT.git().required(workspace, "Staging failed", List.of("add", "--all"));
        assertThrows(FailedRunException.class, () -> GuardedProject.at(workspace).verified());
        Files.delete(deciding);
        assertDoesNotThrow(() -> GuardedProject.at(workspace).verified());
    }

    /*
     * The directory of an example can hold files that belong to nobody here: those of a project or of a
     * repository of its own.
     */
    @ParameterizedTest
    @ValueSource(strings = {".adocent", ".git"})
    @SneakyThrows
    void judgesNoDirectoryWithAnOwnerOfItsOwn(String marker, @TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Path directory = Files.createDirectory(workspace.resolve(NESTED));
        contradicted(directory);
        assertThrows(FailedRunException.class, () -> GuardedProject.at(workspace).verified());
        Files.createDirectory(directory.resolve(marker));
        assertDoesNotThrow(() -> GuardedProject.at(workspace).verified());
    }

    @Test
    @SneakyThrows
    void judgesNoDirectoryReachedThroughALink(@TempDir Path workspace, @TempDir Path outside) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        contradicted(outside);
        Files.createSymbolicLink(workspace.resolve(NESTED), outside);
        assertDoesNotThrow(() -> GuardedProject.at(workspace).verified());
    }

    @Test
    @SneakyThrows
    void readsNothingAboveAFileThatDeclaresItselfTopmost(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Files.writeString(Files.createDirectory(workspace.resolve(NESTED)).resolve(EDITOR), "root = true\n");
        String reason = GuardedProject.refusal(() -> GuardedProject.at(workspace).verified());
        assertTrue(reason.contains("docs/manual.adoc is unspecified"), reason);
    }

    @Test
    @SneakyThrows
    void readsNoEditorSettingsThroughALink(@TempDir Path workspace, @TempDir Path outside) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Files.move(workspace.resolve(EDITOR), outside.resolve(EDITOR));
        Files.createSymbolicLink(workspace.resolve(EDITOR), outside.resolve(EDITOR));
        String reason = GuardedProject.refusal(() -> GuardedProject.at(workspace).verified());
        assertTrue(reason.contains("is a symbolic link"), reason);
    }

    /*
     * A committed directory can be laid out like the inside of a repository, with a configuration that names
     * programs. Git answers nothing about it.
     */
    @Test
    @SneakyThrows
    void refusesAProjectLaidOutLikeTheInsideOfARepository(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Path project = Files.createDirectory(workspace.resolve(NESTED));
        GuardedProject.initialized(project);
        Files.createDirectory(project.resolve("objects"));
        Files.createDirectory(project.resolve("refs"));
        Files.writeString(project.resolve("HEAD"), "ref: refs/heads/main\n");
        Files.writeString(project.resolve("config"), "[core]\n\tbare = false\n\tworktree = .\n");
        String reason = GuardedProject.refusal(() -> GuardedProject.at(project).verified());
        assertTrue(reason.contains("Git could not tell which attributes it reads"), reason);
    }

    /*
     * Reading a named pipe waits for somebody to write to it.
     */
    @Test
    @SneakyThrows
    void refusesEditorSettingsThatAreNoFile(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GuardedProject.initialized(workspace);
        Path pipe = Files.createDirectory(workspace.resolve(NESTED)).resolve(EDITOR);
        assertEquals(0, new ProcessBuilder("mkfifo", pipe.toString()).start().waitFor());
        String reason = GuardedProject.refusal(() -> GuardedProject.at(workspace).verified());
        assertTrue(reason.contains("has to be a regular file"), reason);
    }

    /*
     * A project below the top of its repository is governed by the files above it as well, and by none
     * above the repository.
     */
    @Test
    @SneakyThrows
    void readsTheFilesFromTheTopOfTheRepositoryDown(@TempDir Path outside) {
        Files.writeString(outside.resolve(EDITOR), OWN_EDITOR_SETTINGS);
        Path workspace = Files.createDirectory(outside.resolve("repository"));
        IsolatedAccount.repositoryAt(workspace);
        Path nested = Files.createDirectory(workspace.resolve(NESTED));
        assertThrows(FailedRunException.class, () -> GuardedProject.at(nested).verified());
        Files.writeString(workspace.resolve(EDITOR), OWN_EDITOR_SETTINGS);
        Files.writeString(workspace.resolve(ATTRIBUTES), OWN_ATTRIBUTES);
        String reason = GuardedProject.refusal(() -> GuardedProject.at(nested).verified());
        assertTrue(reason.contains("Git does not ignore"), reason);
    }

    @SneakyThrows
    private static void contradicted(Path directory) {
        Files.writeString(directory.resolve(EDITOR), "[*]\nindent_size = 3\n");
        Files.writeString(directory.resolve(ATTRIBUTES), "* -text\n");
    }
}

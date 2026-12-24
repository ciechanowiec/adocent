package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * What an initialization does beyond synchronizing the project files: creating the repository where
 * there is none, committing in the repository it created, writing the starter document once, and
 * refusing where any of this would do harm.
 */
class NewProjectInitializationTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    private static final String README = "README.adoc";

    private static final String HAND_EDIT = "hand edited\n";

    private static final String ADOCENT = ".adocent";

    private static final String GIT = ".git";

    @Test
    @SneakyThrows
    void createsARepositoryAndCommitsEverythingWhereThereIsNone(@TempDir Path workspace) {
        Files.writeString(workspace.resolve("notes.txt"), HAND_EDIT);
        Synchronization synchronization = new Initialization(workspace, ACCOUNT).performed();
        assertTrue(Files.isDirectory(workspace.resolve(GIT)));
        assertEquals(InitialCommit.SUBJECT, synchronization.commit().orElseThrow().subject());
        assertEquals("1", git(workspace, "rev-list", "--count", "HEAD"));
        assertEquals("", git(workspace, "status", "--porcelain"));
        assertTrue(git(workspace, "ls-files").lines().anyMatch("notes.txt"::equals));
    }

    @Test
    @SneakyThrows
    void writesTheReadmeTemplateIntoTheRepositoryItCreates(@TempDir Path workspace) {
        Synchronization synchronization = new Initialization(workspace, ACCOUNT).performed();
        assertTrue(new InitializationResource(README).matches(workspace.resolve(README)));
        assertTrue(
            synchronization.files().contains(
                new Synchronization.File(workspace.resolve(README), Synchronization.Change.CREATED)
            )
        );
    }

    @Test
    @SneakyThrows
    void keepsAnExistingReadmeInTheRepositoryItCreates(@TempDir Path workspace) {
        Files.writeString(workspace.resolve(README), HAND_EDIT);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(HAND_EDIT, Files.readString(workspace.resolve(README)));
    }

    @Test
    @SneakyThrows
    void writesTheReadmeTemplateIntoARepositoryThatAlreadyExists(@TempDir Path workspace) {
        repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        assertTrue(new InitializationResource(README).matches(workspace.resolve(README)));
    }

    @Test
    @SneakyThrows
    void bringsBackNoReadmeTheAuthorRemoved(@TempDir Path workspace) {
        new Initialization(workspace, ACCOUNT).performed();
        Files.delete(workspace.resolve(README));
        new Initialization(workspace, ACCOUNT).performed();
        assertFalse(Files.exists(workspace.resolve(README)));
    }

    @Test
    @SneakyThrows
    void commitsNothingInAnExistingRepositoryThatHasNoCommitYet(@TempDir Path workspace) {
        repositoryAt(workspace);
        Synchronization synchronization = new Initialization(workspace, IsolatedAccount.anonymous()).performed();
        assertTrue(synchronization.commit().isEmpty());
        assertTrue(synchronization.tree().isEmpty());
        assertEquals("", git(workspace, "ls-files"));
    }

    @Test
    @SneakyThrows
    void makesNoCommitInARepositoryThatHasOne(@TempDir Path workspace) {
        new Initialization(workspace, ACCOUNT).performed();
        Files.writeString(workspace.resolve("notes.txt"), HAND_EDIT);
        Synchronization again = new Initialization(workspace, ACCOUNT).performed();
        assertTrue(again.commit().isEmpty());
        assertTrue(again.tree().isEmpty());
        assertEquals("1", git(workspace, "rev-list", "--count", "HEAD"));
    }

    @Test
    @SneakyThrows
    void refusesToCreateARepositoryInTheHomeDirectory(@TempDir Path workspace) {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> new Initialization(workspace, IsolatedAccount.homedAt(workspace)).performed()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("the home directory"));
        assertFalse(Files.exists(workspace.resolve(GIT)));
        assertFalse(Files.exists(workspace.resolve(ADOCENT)));
    }

    @Test
    void refusesToCreateARepositoryInTheFilesystemRoot() {
        Path root = Path.of("").toAbsolutePath().getRoot();
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("the file system root"));
    }

    @Test
    @SneakyThrows
    void refusesToCommitWithoutAConfiguredIdentityBeforeWritingAnything(@TempDir Path workspace) {
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> new Initialization(workspace, IsolatedAccount.anonymous()).performed()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("git config --global user.email"));
        assertFalse(Files.exists(workspace.resolve(GIT)));
        assertFalse(Files.exists(workspace.resolve(ADOCENT)));
    }

    @Test
    @SneakyThrows
    void needsNoIdentityInARepositoryThatAlreadyHasACommit(@TempDir Path workspace) {
        new Initialization(workspace, ACCOUNT).performed();
        Files.delete(workspace.resolve(GUIDELINE));
        new Initialization(workspace, IsolatedAccount.anonymous()).performed();
        assertTrue(Files.isRegularFile(workspace.resolve(GUIDELINE)));
    }

    @SneakyThrows
    private static void repositoryAt(Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
    }

    private static String git(Path workspace, String... arguments) {
        return ACCOUNT.git().required(workspace, "The test could not read the repository", List.of(arguments))
            .output()
            .strip();
    }
}

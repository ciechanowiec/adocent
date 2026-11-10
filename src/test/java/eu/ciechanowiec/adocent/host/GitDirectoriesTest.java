package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitDirectoriesTest {

    private static final String MARKER = ".git";

    private static final GitProgram ABSENT_GIT = new GitProgram("adocent-no-such-git", Map.of());

    @Test
    @SneakyThrows
    void findsTheDataOfAnOrdinaryCloneInTheGitDirectoryOfItsRootWithoutAskingGit(@TempDir Path root) {
        Files.createDirectory(root.resolve(MARKER));
        GitDirectories directories = GitDirectories.of(new ProjectRepository(root), ABSENT_GIT);
        assertEquals(new GitDirectories(root.resolve(MARKER), root.resolve(MARKER)), directories);
        assertFalse(directories.apartFrom(root));
        assertEquals(Path.of(""), directories.withinCommon());
    }

    @Test
    @SneakyThrows
    void findsTheDataOfALinkedWorktreeUnderTheCommonDirectoryOfTheMainOne(@TempDir Path workspace) {
        Path linked = SeparatedRepositories.worktree(workspace);
        GitDirectories directories = GitDirectories.of(
            new ProjectRepository(linked), IsolatedAccount.configured().git()
        );
        Path common = workspace.resolve("main").resolve(MARKER).toRealPath();
        assertEquals(
            new GitDirectories(common.resolve("worktrees").resolve(SeparatedRepositories.WORKTREE), common), directories
        );
        assertTrue(directories.apartFrom(linked));
        assertEquals(Path.of("worktrees", SeparatedRepositories.WORKTREE), directories.withinCommon());
    }

    @Test
    @SneakyThrows
    void findsTheDataOfASubmoduleInItsOwnDirectoryUnderTheSuperproject(@TempDir Path workspace) {
        Path submodule = SeparatedRepositories.submodule(workspace);
        GitDirectories directories = GitDirectories.of(
            new ProjectRepository(submodule), IsolatedAccount.configured().git()
        );
        Path own = workspace.resolve("superproject").resolve(MARKER).resolve("modules")
            .resolve(SeparatedRepositories.SUBMODULE).toRealPath();
        assertEquals(new GitDirectories(own, own), directories);
        assertTrue(directories.apartFrom(submodule));
        assertEquals(Path.of(""), directories.withinCommon());
    }

    @Test
    @SneakyThrows
    void stopsTheRunWhenTheGitFileNamesNoRepository(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("detached"));
        Files.writeString(root.resolve(MARKER), "gitdir: " + workspace.resolve("gone") + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        GitProgram git = IsolatedAccount.configured().git();
        FailedRunException failure = assertThrows(FailedRunException.class, () -> GitDirectories.of(repository, git));
        assertTrue(messageOf(failure).startsWith("Git could not tell where it keeps the data of"), messageOf(failure));
    }

    @Test
    @SneakyThrows
    void refusesAGitDirectoryOutsideTheCommonOne(@TempDir Path workspace) {
        Path own = Files.createDirectory(workspace.resolve("own"));
        Path common = Files.createDirectory(workspace.resolve("common"));
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> GitDirectories.of(
                linked(workspace), answering(workspace, own + "\n" + common)
            )
        );
        assertTrue(messageOf(failure).contains("outside its common directory"), messageOf(failure));
    }

    @Test
    @SneakyThrows
    void refusesAnAnswerNamingOneDirectoryOnly(@TempDir Path workspace) {
        Path own = Files.createDirectory(workspace.resolve("own"));
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> GitDirectories.of(linked(workspace), answering(workspace, own.toString()))
        );
        assertTrue(messageOf(failure).startsWith("Git did not tell where it keeps the data of"), messageOf(failure));
    }

    @Test
    @SneakyThrows
    void refusesADirectoryThatIsNotThere(@TempDir Path workspace) {
        Path gone = workspace.resolve("gone");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> GitDirectories.of(
                linked(workspace), answering(workspace, gone + "\n" + gone)
            )
        );
        assertTrue(messageOf(failure).startsWith("The Git directory " + gone + " can't be read"), messageOf(failure));
    }

    /*
     * A .git file shipped inside a downloaded project could name any repository of the account, which
     * would then be mounted into the container beside the project.
     */
    @Test
    @SneakyThrows
    void refusesAGitFileNamingAnUnrelatedRepository(@TempDir Path workspace) {
        Path unrelated = Files.createDirectory(workspace.resolve("private"));
        IsolatedAccount.repositoryAt(unrelated);
        assertRefused(forged(workspace, unrelated.resolve(MARKER)), "in no layout that Git writes");
    }

    @Test
    @SneakyThrows
    void refusesAGitFileNamingTheWorktreeDirectoryOfAnotherWorkTree(@TempDir Path workspace) {
        SeparatedRepositories.worktree(workspace);
        Path stolen = workspace.resolve("main").resolve(MARKER).resolve("worktrees").resolve(
            SeparatedRepositories.WORKTREE
        );
        assertRefused(forged(workspace, stolen), "in no layout that Git writes");
    }

    @Test
    @SneakyThrows
    void refusesAGitFileNamingTheModuleDirectoryOfAnotherSuperproject(@TempDir Path workspace) {
        SeparatedRepositories.submodule(workspace);
        Path stolen = workspace.resolve("superproject").resolve(MARKER).resolve("modules")
            .resolve(SeparatedRepositories.SUBMODULE);
        assertRefused(forged(workspace, stolen), "in no layout that Git writes");
    }

    @Test
    @SneakyThrows
    void refusesAGitFileNamingARepositoryThatHoldsTheRoot(@TempDir Path workspace) {
        Path vault = Files.createDirectory(workspace.resolve("vault"));
        IsolatedAccount.configured().git().required(
            vault, "Preparing the test repository failed", List.of("init", "--bare", "--quiet")
        );
        Path root = Files.createDirectory(vault.resolve("project"));
        Files.writeString(root.resolve(MARKER), "gitdir: " + vault + "\n");
        assertRefused(new ProjectRepository(root), "in a directory holding the repository itself");
    }

    @Test
    @SneakyThrows
    void refusesAGitEntryThatIsASymbolicLink(@TempDir Path workspace) {
        Path unrelated = Files.createDirectory(workspace.resolve("private"));
        IsolatedAccount.repositoryAt(unrelated);
        Path root = Files.createDirectory(workspace.resolve("project"));
        Files.createSymbolicLink(root.resolve(MARKER), unrelated.resolve(MARKER));
        assertRefused(new ProjectRepository(root), "is a symbolic link");
    }

    private static void assertRefused(ProjectRepository repository, String reason) {
        GitProgram git = IsolatedAccount.configured().git();
        FailedRunException failure = assertThrows(FailedRunException.class, () -> GitDirectories.of(repository, git));
        assertTrue(messageOf(failure).contains(reason), messageOf(failure));
    }

    @SneakyThrows
    private static ProjectRepository forged(Path workspace, Path named) {
        Path root = Files.createDirectory(workspace.resolve("downloaded"));
        Files.writeString(root.resolve(MARKER), "gitdir: " + named + "\n");
        return new ProjectRepository(root);
    }

    @SneakyThrows
    private static ProjectRepository linked(Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("linked"));
        Files.writeString(root.resolve(MARKER), "gitdir: elsewhere\n");
        return new ProjectRepository(root);
    }

    /*
     * A real program called in the place of Git, answering every question with the given lines, which
     * is what reaches the shapes of an answer that no repository Git makes would give.
     */
    @SneakyThrows
    private static GitProgram answering(Path workspace, String lines) {
        Path answer = Files.writeString(workspace.resolve("answer.txt"), lines + "\n");
        Path program = workspace.resolve("git");
        Files.writeString(program, "#!/bin/sh\ncat '" + answer + "'\n");
        Files.setPosixFilePermissions(program, PosixFilePermissions.fromString("rwx------"));
        return new GitProgram(program.toString(), Map.of());
    }

    private static String messageOf(Throwable failure) {
        return Optional.ofNullable(failure.getMessage()).orElse("");
    }
}

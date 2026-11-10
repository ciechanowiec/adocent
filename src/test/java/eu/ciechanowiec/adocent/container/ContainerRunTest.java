package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.SeparatedRepositories;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContainerRunTest {

    private static final String LINT = "lint";

    private static final String MARKER = ".git";

    private static final String SOURCE = "type=bind,\"source=";

    @Test
    void mountsTheRepositoryReadWriteAtTheFixedPlace(@TempDir Path root) {
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand(LINT));
        assertEquals(List.of(SOURCE + root + "\",target=/workspace"), options(run));
    }

    /*
     * A folder macOS shows as "Raport 2024/25" is stored with a colon, which the volume option of
     * Docker reads as the separator between the host path and the place it is mounted at.
     */
    @Test
    @SneakyThrows
    void mountsARepositoryWhosePathHoldsAColonAsOneSource(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("Raport 2024:25"));
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand(LINT));
        assertEquals(List.of(SOURCE + root + "\",target=/workspace"), options(run));
    }

    @Test
    @SneakyThrows
    void mountsARepositoryWhosePathHoldsACommaAndAQuotationMarkAsOneSource(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("Notes, \"drafts\""));
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand(LINT));
        assertEquals(
            List.of(SOURCE + workspace + "/Notes, \"\"drafts\"\"\",target=/workspace"), options(run)
        );
    }

    @Test
    void restatesEveryInputPathInsideTheMount(@TempDir Path root) {
        ContainerCommand command = new ContainerCommand(
            LINT,
            List.of(
                new SafePath(root.resolve("README.adoc")),
                new SafePath(root.resolve("chapters").resolve("one.adoc"))
            ),
            List.of("--format", "json")
        );
        ContainerRun run = new ContainerRun(new SafePath(root), command);
        assertEquals(
            List.of(LINT, "/workspace/README.adoc", "/workspace/chapters/one.adoc", "--format", "json"),
            run.arguments()
        );
    }

    @Test
    void restatesTheRepositoryRootItselfAsTheMountedDirectory(@TempDir Path root) {
        ContainerCommand command = new ContainerCommand(LINT, List.of(new SafePath(root)), List.of());
        ContainerRun run = new ContainerRun(new SafePath(root), command);
        assertEquals(List.of(LINT, "/workspace"), run.arguments());
    }

    @Test
    void statesACommandWithoutInputsAsItsNameAlone(@TempDir Path root) {
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand("rules"));
        assertEquals(List.of("rules"), run.arguments());
    }

    @Test
    @SneakyThrows
    void appliesProjectPathSafetyToTheMountedPath(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("repository"));
        Files.createDirectory(root.resolve(MARKER));
        ContainerRun run = ContainerRun.of(
            new ProjectRepository(root), new ContainerCommand(LINT), GitProgram.inherited()
        );
        assertEquals(new SafePath(root), run.mount());
    }

    /*
     * Git inside the container found a .git file naming a host path it can't see, so every question
     * about a linked worktree failed with "not a git repository".
     */
    @Test
    @SneakyThrows
    void mountsTheCommonGitDirectoryOfALinkedWorktreeReadOnlyAndPointsGitAtIt(@TempDir Path workspace) {
        Path linked = SeparatedRepositories.worktree(workspace);
        ContainerRun run = ContainerRun.of(
            new ProjectRepository(linked), new ContainerCommand(LINT), IsolatedAccount.configured().git()
        );
        Path common = workspace.resolve("main").resolve(MARKER).toRealPath();
        assertEquals(
            List.of(
                SOURCE + linked + "\",target=/workspace",
                SOURCE + common + "\",target=/git-common,readonly"
            ),
            options(run)
        );
        assertEquals(
            List.of("GIT_DIR=/git-common/worktrees/draft", "GIT_WORK_TREE=/workspace", "GIT_OPTIONAL_LOCKS=0"),
            run.environment()
        );
    }

    @Test
    @SneakyThrows
    void pointsGitAtTheMountedDirectoryOfASubmoduleItself(@TempDir Path workspace) {
        Path submodule = SeparatedRepositories.submodule(workspace);
        ContainerRun run = ContainerRun.of(
            new ProjectRepository(submodule), new ContainerCommand(LINT), IsolatedAccount.configured().git()
        );
        Path own = workspace.resolve("superproject").resolve(MARKER).resolve("modules").resolve("chapters")
            .toRealPath();
        assertEquals(
            List.of(
                SOURCE + submodule + "\",target=/workspace",
                SOURCE + own + "\",target=/git-common,readonly"
            ),
            options(run)
        );
        assertEquals(
            List.of("GIT_DIR=/git-common", "GIT_WORK_TREE=/workspace", "GIT_OPTIONAL_LOCKS=0"), run.environment()
        );
    }

    @Test
    @SneakyThrows
    void preparesNoRunAndSoNoMountForAGitFileNamingAnUnrelatedRepository(@TempDir Path workspace) {
        Path unrelated = Files.createDirectory(workspace.resolve("private"));
        IsolatedAccount.repositoryAt(unrelated);
        Path root = Files.createDirectory(workspace.resolve("downloaded"));
        Files.writeString(root.resolve(MARKER), "gitdir: " + unrelated.resolve(MARKER) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        GitProgram git = IsolatedAccount.configured().git();
        assertThrows(FailedRunException.class, () -> ContainerRun.of(repository, new ContainerCommand(LINT), git));
    }

    @Test
    void startsTheContainerOfAnOrdinaryCloneWithNoVariables(@TempDir Path root) {
        assertEquals(List.of(), new ContainerRun(new SafePath(root), new ContainerCommand(LINT)).environment());
    }

    @Test
    @SneakyThrows
    void takesOnlyThoseInputsThatProjectPathSafetyVerified(@TempDir Path workspace, @TempDir Path elsewhere) {
        Path root = Files.createDirectory(workspace.resolve("repository"));
        Files.createDirectory(root.resolve(MARKER));
        ProjectRepository repository = new ProjectRepository(root);
        List<SafePath> inputs = Stream.of(root.resolve("README.adoc"), elsewhere.resolve("README.adoc"))
            .map(repository::verified)
            .flatMap(Optional::stream)
            .toList();
        ContainerRun run = ContainerRun.of(
            repository, new ContainerCommand(LINT, inputs, List.of()), GitProgram.inherited()
        );
        assertEquals(List.of(LINT, "/workspace/README.adoc"), run.arguments());
    }

    private static List<String> options(ContainerRun run) {
        return run.mounts().stream().map(BindMount::option).toList();
    }
}

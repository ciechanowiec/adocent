package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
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

    @Test
    void mountsTheRepositoryReadWriteAtTheFixedPlace(@TempDir Path root) {
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand(LINT));
        assertEquals(List.of("type=bind,\"source=" + root + "\",target=/workspace"), options(run));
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
        assertEquals(List.of("type=bind,\"source=" + root + "\",target=/workspace"), options(run));
    }

    @Test
    @SneakyThrows
    void mountsARepositoryWhosePathHoldsACommaAndAQuotationMarkAsOneSource(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("Notes, \"drafts\""));
        ContainerRun run = new ContainerRun(new SafePath(root), new ContainerCommand(LINT));
        assertEquals(
            List.of("type=bind,\"source=" + workspace + "/Notes, \"\"drafts\"\"\",target=/workspace"), options(run)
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
        ContainerRun run = ContainerRun.of(new ProjectRepository(root), new ContainerCommand(LINT));
        assertEquals(new SafePath(root), run.mount());
    }

    @Test
    @SneakyThrows
    void takesOnlyThoseInputsThatProjectPathSafetyVerified(@TempDir Path workspace, @TempDir Path elsewhere) {
        Path root = Files.createDirectory(workspace.resolve("repository"));
        ProjectRepository repository = new ProjectRepository(root);
        List<SafePath> inputs = Stream.of(root.resolve("README.adoc"), elsewhere.resolve("README.adoc"))
            .map(repository::verified)
            .flatMap(Optional::stream)
            .toList();
        ContainerRun run = ContainerRun.of(repository, new ContainerCommand(LINT, inputs, List.of()));
        assertEquals(List.of(LINT, "/workspace/README.adoc"), run.arguments());
    }

    private static List<String> options(ContainerRun run) {
        return run.mounts().stream().map(BindMount::option).toList();
    }
}

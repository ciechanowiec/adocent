package eu.ciechanowiec.adocent.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.SeparatedRepositories;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The vector is asserted whole rather than element by element, because what the container may reach
 * is decided as much by what the vector leaves out as by what it carries.
 */
class DockerInvocationTest {

    private static final String DOCKER = "docker";

    private static final String MOUNT = "--mount";

    private static final String LINT = "lint";

    private static final String IMAGE = "ghcr.io/ciechanowiec/adocent@sha256:" + "0123456789abcdef".repeat(4);

    private static final String LOCAL_IMAGE = "sha256:" + "0123456789abcdef".repeat(4);

    private static final long ONE_MOUNT = 1;

    private static final int IMAGE_AND_COMMAND = 5;

    private static final HostSystem LINUX = new HostSystem("Linux");

    private static final HostSystem MAC_OS = new HostSystem("Mac OS X");

    @Test
    void buildsTheWholeArgumentVectorOfAContainerCommand(@TempDir Path root) {
        assertEquals(
            List.of(
                DOCKER, "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                MOUNT, "type=bind,\"source=" + root + "\",target=/workspace",
                "--workdir", "/workspace",
                IMAGE,
                LINT, "/workspace/README.adoc", "--format", "json"
            ),
            invocation(MAC_OS).argumentsFor(run(root))
        );
    }

    /*
     * A JAR the installer built names the image the local store resolves, and the vector carries that
     * name where it carries a released one. Everything the container may and may not reach is decided
     * the same way either side of that difference.
     */
    @Test
    void namesAnImageBuiltOnTheHostWhereItNamesAReleasedOne(@TempDir Path root) {
        assertEquals(
            List.of(
                DOCKER, "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                MOUNT, "type=bind,\"source=" + root + "\",target=/workspace",
                "--workdir", "/workspace",
                LOCAL_IMAGE,
                LINT, "/workspace/README.adoc", "--format", "json"
            ),
            new DockerInvocation(new DockerCommand(DOCKER), new RuntimeImage(LOCAL_IMAGE), MAC_OS)
                .argumentsFor(run(root))
        );
    }

    @Test
    @SneakyThrows
    void runsTheContainerUnderTheIdentityOwningTheRepositoryRootOnLinux(@TempDir Path root) {
        String identity = "%d:%d".formatted(
            ((Number) Files.getAttribute(root, "unix:uid")).intValue(),
            ((Number) Files.getAttribute(root, "unix:gid")).intValue()
        );
        assertEquals(
            List.of(
                DOCKER, "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                MOUNT, "type=bind,\"source=" + root + "\",target=/workspace",
                "--workdir", "/workspace",
                "--user", identity,
                IMAGE,
                LINT, "/workspace/README.adoc", "--format", "json"
            ),
            invocation(LINUX).argumentsFor(run(root))
        );
    }

    @Test
    void mountsTheProjectRepositoryAndNothingElse(@TempDir Path root) {
        List<String> arguments = invocation(LINUX).argumentsFor(run(root));
        assertEquals(ONE_MOUNT, arguments.stream().filter(MOUNT::equals).count());
        String home = System.getProperty("user.home");
        assertTrue(arguments.stream().noneMatch(argument -> argument.contains("docker.sock")));
        assertTrue(arguments.stream().noneMatch(argument -> argument.contains(home)));
    }

    /*
     * The volume option splits its value at every colon, so a repository path holding one, as a macOS
     * folder shown as "Raport 2024/25" does, made Docker refuse the run with too many colons.
     */
    @Test
    @SneakyThrows
    void mountsARepositoryWhosePathHoldsAColonAndACommaThroughTheMountOption(@TempDir Path workspace) {
        Path root = Files.createDirectory(workspace.resolve("Raport 2024:25, final"));
        List<String> arguments = invocation(MAC_OS).argumentsFor(run(root));
        assertFalse(arguments.contains("--volume"));
        assertEquals(
            "type=bind,\"source=" + root + "\",target=/workspace", arguments.get(arguments.indexOf(MOUNT) + 1)
        );
    }

    @Test
    @SneakyThrows
    void showsALinkedWorktreeItsCommonGitDirectoryReadOnlyAndTellsGitWhereItIs(@TempDir Path workspace) {
        Path linked = SeparatedRepositories.worktree(workspace);
        ContainerRun run = ContainerRun.of(
            new ProjectRepository(linked), new ContainerCommand(LINT), IsolatedAccount.configured().git()
        );
        Path common = workspace.resolve("main").resolve(".git").toRealPath();
        assertEquals(
            List.of(
                DOCKER, "run", "--rm", "--interactive",
                "--network", "none",
                "--cap-drop", "ALL",
                MOUNT, "type=bind,\"source=" + linked + "\",target=/workspace",
                MOUNT, "type=bind,\"source=" + common + "\",target=/git-common,readonly",
                "--env", "GIT_DIR=/git-common/worktrees/draft",
                "--env", "GIT_WORK_TREE=/workspace",
                "--env", "GIT_OPTIONAL_LOCKS=0",
                "--workdir", "/workspace",
                IMAGE,
                LINT
            ),
            invocation(MAC_OS).argumentsFor(run)
        );
    }

    @Test
    void grantsTheContainerNoNetworkAndNoLinuxCapability(@TempDir Path root) {
        List<String> arguments = invocation(MAC_OS).argumentsFor(run(root));
        assertTrue(arguments.contains("--network"));
        assertEquals("none", arguments.get(arguments.indexOf("--network") + 1));
        assertTrue(arguments.contains("--cap-drop"));
        assertEquals("ALL", arguments.get(arguments.indexOf("--cap-drop") + 1));
        assertFalse(arguments.contains("--cap-add"));
        assertFalse(arguments.contains("--privileged"));
    }

    @Test
    void namesTheRuntimeImageByItsDigestAndLetsTheCommandFollowIt(@TempDir Path root) {
        List<String> arguments = invocation(MAC_OS).argumentsFor(run(root));
        assertEquals(
            List.of(IMAGE, LINT, "/workspace/README.adoc", "--format", "json"),
            arguments.subList(arguments.size() - IMAGE_AND_COMMAND, arguments.size())
        );
    }

    private static DockerInvocation invocation(HostSystem system) {
        return new DockerInvocation(new DockerCommand(), new RuntimeImage(IMAGE), system);
    }

    private static ContainerRun run(Path root) {
        ContainerCommand command = new ContainerCommand(
            LINT, List.of(new SafePath(root.resolve("README.adoc"))), List.of("--format", "json")
        );
        return new ContainerRun(new SafePath(root), command);
    }
}

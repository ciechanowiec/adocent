package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.cli.Adocent;
import eu.ciechanowiec.adocent.cli.ConsoleStreams;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;

/**
 * One workspace, run against by the commands from where the commands really run.
 *
 * <p>The run carries no image reference, exactly as the copy of adocent inside the runtime image
 * carries none, so it performs the command here rather than handing it to a Docker daemon. What a
 * command does is what happens inside the image, so reading it at this boundary reads the command
 * itself and leaves the dispatch to the readings that are about dispatch.
 *
 * @param workspace the directory the commands are run over
 */
record BoundaryRun(Path workspace) {

    private static final String MARKER = ".git";

    private static final String INITIALIZE = "init";

    private static final ContainerBoundary IN_IMAGE = new ContainerBoundary(
        new RuntimeImageReference("/container/no-such-reference.txt")
    );

    /**
     * Makes a workspace the project repository the commands accept.
     *
     * <p>The marker of a repository root is written first, because initialization is refused
     * outside a repository, and the project is then initialized the way an author initializes one.
     *
     * @param workspace the directory to initialize
     * @return the run over that workspace
     */
    @SneakyThrows
    static BoundaryRun initialized(Path workspace) {
        Files.createDirectories(workspace.resolve(MARKER));
        BoundaryRun run = new BoundaryRun(workspace);
        run.performed(INITIALIZE);
        return run;
    }

    /**
     * Performs one command over the workspace, the way the command line performs it.
     *
     * @param arguments the command and its arguments, as the command line would pass them
     * @return the exit code of the run and everything it wrote
     */
    Completion performed(String... arguments) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ConsoleStreams streams = new ConsoleStreams(
            new PrintStream(produced, true, StandardCharsets.UTF_8),
            new PrintStream(reported, true, StandardCharsets.UTF_8),
            false
        );
        ExitCode code = new Adocent(streams, this.workspace(), IN_IMAGE).execute(arguments);
        return new Completion(
            code, produced.toString(StandardCharsets.UTF_8), reported.toString(StandardCharsets.UTF_8)
        );
    }
}

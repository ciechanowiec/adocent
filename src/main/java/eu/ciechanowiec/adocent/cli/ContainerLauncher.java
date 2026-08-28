package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerAvailability;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.DockerProcess;
import java.util.Optional;

/**
 * The host side of a container command.
 *
 * <p>It does three things and stops. It checks that Docker can serve the command at all, it starts
 * the runtime image on the streams of the person who ran adocent, and it hands back what the
 * container returned. The exit code is never rewritten here, because the container is the one that
 * ran the command and its verdict is the run's verdict. An unusable Docker is the one case adocent
 * answers for the container, and it answers with the failure exit code and one diagnostic.
 *
 * <p>A code the exit code scheme does not carry did not come from the copy of adocent inside the
 * image. It comes from the container runtime, which is how an out-of-memory kill and a rejected
 * container option reach the host, and it becomes the failure exit code like any other run that did
 * not finish. What such a run would otherwise have is no diagnostic at all, because the container
 * that was killed never wrote one, so the launcher writes the one the failure exit code is owed and
 * names the code it read.
 *
 * <p>The launcher sits in this package rather than beside the Docker types because producing an exit
 * code is what this package is for. Nothing here knows what a command does once it is inside.
 */
public final class ContainerLauncher {

    private final DockerInvocation invocation;

    private final ConsoleStreams streams;

    /**
     * Creates the host side of a container command.
     *
     * @param invocation the argument vector the Docker executable is called with
     * @param streams    the streams the run writes its output and its diagnostics to
     */
    public ContainerLauncher(DockerInvocation invocation, ConsoleStreams streams) {
        this.invocation = invocation;
        this.streams = streams;
    }

    /**
     * Runs one container command to its exit code.
     *
     * @param run the container command together with the repository it works on
     * @return the exit code the container returned, unchanged, or the failure exit code when Docker
     *         cannot serve the command
     */
    public int started(ContainerRun run) {
        Optional<String> obstruction = new DockerAvailability(this.invocation.docker())
            .obstruction();
        obstruction.ifPresent(this.streams::report);
        return obstruction
            .map(_ -> ExitCode.FAILED.code())
            .orElseGet(() -> this.passedThrough(run));
    }

    private int passedThrough(ContainerRun run) {
        int returned = new DockerProcess(this.invocation.argumentsFor(run)).passedThrough();
        if (ExitCode.carrying(returned).isEmpty()) {
            this.streams.report(
                ("The container ended with the code %d, which adocent never returns, so the run "
                    + "did not finish inside the runtime image").formatted(returned)
            );
        }
        return returned;
    }
}

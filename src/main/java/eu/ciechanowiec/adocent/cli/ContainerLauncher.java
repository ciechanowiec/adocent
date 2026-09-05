package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.CapturedCall;
import eu.ciechanowiec.adocent.container.ContainerRun;
import eu.ciechanowiec.adocent.container.DockerAvailability;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.container.DockerProcess;
import eu.ciechanowiec.adocent.report.Progress;
import java.util.Optional;

/**
 * The host side of a container command.
 *
 * <p>It does three things and stops. It checks that Docker can serve the command at all, it starts
 * the runtime image and reads what it produced and reported, and it hands back what the container
 * answered with. The exit code is never rewritten here, because the container is the one that ran the
 * command and its verdict is the run's verdict. An unusable Docker is the one case adocent answers for
 * the container, and it answers with the failure exit code and one diagnostic.
 *
 * <p>A code the exit code scheme does not carry did not come from the copy of adocent inside the
 * image. It comes from the container runtime, which is how an out-of-memory kill and a rejected
 * container option reach the host, and it becomes the failure exit code like any other run that did
 * not finish. What such a run would otherwise have is no diagnostic at all, because the container
 * that was killed never wrote one, so the launcher writes the one the failure exit code is owed and
 * names the code it read.
 *
 * <p>What the container reported is passed on as it stands rather than restated. It was written by
 * the copy of adocent inside the image, which already said what stopped the run, and the host knows
 * nothing about it that the container did not write down. It is passed on after the progress of the
 * run has been taken back, so a diagnostic is never drawn over by a frame still on its way out.
 *
 * <p>The launcher sits in this package rather than beside the Docker types because producing an exit
 * code is what this package is for. Nothing here knows what a command does once it is inside.
 */
public final class ContainerLauncher {

    private static final String NOTHING = "";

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
     * Runs one container command to what it answered with.
     *
     * @param run   the container command together with the repository it works on
     * @param label what the run is doing, shown while it does it
     * @return the exit code the container returned, unchanged, together with what it produced, or the
     *         failure exit code and nothing at all when Docker cannot serve the command
     */
    public ContainerAnswer started(ContainerRun run, String label) {
        CapturedCall captured = this.captured(run, label);
        this.reported(captured);
        return new ContainerAnswer(captured.code(), captured.output());
    }

    /*
     * The preflight is drawn over by the same progress as the container itself, because a Docker that
     * is starting up answers it slowly and a run waiting on it looks as stopped as a run waiting on a
     * lint.
     */
    private CapturedCall captured(ContainerRun run, String label) {
        try (Progress _ = this.streams.progress(label)) {
            return new DockerAvailability(this.invocation.docker())
                .obstruction()
                .map(ContainerLauncher::refused)
                .orElseGet(() -> new DockerProcess(this.invocation.argumentsFor(run)).captured());
        }
    }

    private static CapturedCall refused(String obstruction) {
        return new CapturedCall(ExitCode.FAILED.code(), NOTHING, obstruction);
    }

    private void reported(CapturedCall captured) {
        Optional.of(captured.diagnostics())
            .filter(reported -> !reported.isBlank())
            .map(String::stripTrailing)
            .ifPresent(this.streams::report);
        if (ExitCode.carrying(captured.code()).isEmpty()) {
            this.streams.report(
                ("The container ended with the code %d, which adocent never returns, so the run "
                    + "did not finish inside the runtime image").formatted(captured.code())
            );
        }
    }
}

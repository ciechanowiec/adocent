package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.DockerInvocation;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.UncontestedRoot;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.Progress;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import picocli.CommandLine.ParseResult;

/**
 * What a command is given to work with.
 *
 * <p>A request performs itself against this rather than against the process it runs in, so a test
 * gives a command real streams and a real directory of its own without touching either.
 *
 * <p>This is also the one place a command crosses into the runtime image. A container command met on
 * the host is not performed here at all: it is handed to the copy of adocent inside the image, and
 * what that copy returns is the verdict of the run. The same command met inside the image is
 * performed, because there is no image left to hand it to.
 *
 * <p>The environment holds the moment the run began, which is what a report closes with. It is taken
 * where the environment is built rather than where a command starts working, so what a report calls
 * the length of the run is the whole wait the person sat through, the start of the runtime image
 * included.
 */
public final class ProjectEnvironment {

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    private final ContainerBoundary boundary;

    private final Instant started;

    private final HostAccount account;

    /**
     * Creates the environment a command performs itself against, at the boundary of the running copy.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     */
    public ProjectEnvironment(ConsoleStreams streams, Path workingDirectory) {
        this(streams, workingDirectory, new ContainerBoundary());
    }

    /**
     * Creates the environment a command performs itself against, at the given boundary.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     * @param boundary         the side of the container boundary the run is on
     */
    public ProjectEnvironment(ConsoleStreams streams, Path workingDirectory, ContainerBoundary boundary) {
        this(streams, workingDirectory, boundary, HostAccount.current());
    }

    /**
     * Creates the environment a command performs itself against, at the given boundary and for the
     * given account.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     * @param boundary         the side of the container boundary the run is on
     * @param account          the account the run works for
     */
    public ProjectEnvironment(
        ConsoleStreams streams, Path workingDirectory, ContainerBoundary boundary, HostAccount account
    ) {
        this.streams = streams;
        this.workingDirectory = workingDirectory;
        this.boundary = boundary;
        this.account = account;
        this.started = Instant.now();
    }

    /**
     * Gives the directory a relative path on the command line is resolved against.
     *
     * @return the working directory of the run
     */
    public Path workingDirectory() {
        return this.workingDirectory;
    }

    /**
     * Gives the account the run works for.
     *
     * @return the home directory and the Git of the run
     */
    public HostAccount account() {
        return this.account;
    }

    /**
     * Writes one line of command output to standard output.
     *
     * @param line the line to write
     */
    public void write(String line) {
        this.streams.write(line);
    }

    /**
     * Gives how long the run has taken so far.
     *
     * @return the wait a report closes with
     */
    public Elapsed elapsed() {
        return Elapsed.since(this.started);
    }

    /**
     * Gives how what a command produces is written.
     *
     * @return the decoration of standard output
     */
    public Decoration decoration() {
        return this.streams.decoration();
    }

    ConsoleStreams streams() {
        return this.streams;
    }

    /*
     * The progress of a command performed where it was asked for, drawn the way a container command
     * is drawn while the runtime image performs it. A person waiting on a lint is waiting on the same
     * thing whichever side of the boundary performs it, and is told so the same way.
     */
    Progress progress(String label) {
        return this.streams.progress(label);
    }

    /*
     * The invocation that crosses into the runtime image, for a request that starts a container of
     * its own rather than handing itself over as a container command. On the host it starts the image
     * the reference names, and inside the image there is nothing left to start.
     */
    Optional<DockerInvocation> crossing() {
        return this.boundary.crossing();
    }

    ExitCode performed(ParseResult parsed) {
        return this.performed(new Invocation(this.workingDirectory).of(parsed));
    }

    /*
     * A container is started only where both sides agree on it: the request states a command that
     * belongs inside the image, because it needs a tool only the image installs, and the run carries a
     * reference to an image to cross into. Every other reading of the pair performs the request where
     * it already is.
     *
     * The request is asked first, and the reference only after. A copy of adocent built outside a
     * release carries a reference that names nothing, and being asked for the image it names is a
     * failure. A host command needs no image, so a run that never crosses never asks, and the copy
     * such a build produces goes on reporting its version and initializing a repository.
     *
     * The root is verified ahead of both, so a repository adocent refuses names the reason it was
     * refused and nothing else. Asking the boundary first would let the missing reference of a build
     * outside a release answer over the top of it. This method is also the one place both a host run
     * and a run inside the image pass through, so the root each of them starts from is verified: the
     * host reads the repository the person is standing in, and the run inside the image reads the
     * repository mounted under it. Where a document is linted from outside its own repository those
     * are two roots, and each is answered for by the run that can see it.
     */
    private ExitCode performed(CommandRequest request) {
        if (request.worksOnProjectRepository()) {
            new UncontestedRoot(this.workingDirectory).verified();
        }
        return request.containerCommand()
            .flatMap(
                command -> this.boundary.crossing()
                    .map(invocation -> new ContainerCrossing(invocation, this))
                    .map(crossing -> crossing.handedOver(request, command))
            ).orElseGet(() -> request.performedIn(this));
    }
}

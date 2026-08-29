package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.host.UncontestedRoot;
import java.nio.file.Path;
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
 */
public final class ProjectEnvironment {

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    private final ContainerBoundary boundary;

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
        this.streams = streams;
        this.workingDirectory = workingDirectory;
        this.boundary = boundary;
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
     * Writes one line of command output to standard output.
     *
     * @param line the line to write
     */
    public void write(String line) {
        this.streams.write(line);
    }

    ExitCode performed(ParseResult parsed) {
        return this.performed(new Invocation(this.workingDirectory).of(parsed));
    }

    /*
     * A container is started only where both sides agree on it: the request states a command that
     * belongs inside the image, and the run carries a reference to an image to cross into. Every
     * other reading of the pair performs the request where it already is.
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
                    .map(invocation -> new ContainerCrossing(invocation, this.streams))
                    .map(crossing -> crossing.handedOver(command, this.workingDirectory))
            )
            .orElseGet(() -> request.performedIn(this));
    }
}

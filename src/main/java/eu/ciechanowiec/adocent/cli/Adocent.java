package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Optional;
import picocli.CommandLine;
import picocli.CommandLine.ParseResult;

/**
 * The entry point of adocent.
 *
 * <p>A run reads its argument vector against the closed grammar, reports the usage of a command when
 * the help option asks for it, and otherwise turns the invocation into a request. Whatever stops the
 * run reaches this class as a {@link FailedRunException}, which is the single place the failure exit code
 * is produced, and it is why a run that does not finish writes one diagnostic to standard error and
 * nothing at all to standard output.
 */
public final class Adocent {

    private static final String UNEXPLAINED = "The run did not finish";

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    private final ContainerBoundary boundary;

    /**
     * Creates a run that writes to the given streams and reads paths relative to the given directory.
     *
     * <p>The run sits at the boundary its own copy of the JAR carries, so it starts the runtime image
     * for a container command when it runs on the host and performs that command itself when it runs
     * inside the image.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     */
    public Adocent(ConsoleStreams streams, Path workingDirectory) {
        this(streams, workingDirectory, new ContainerBoundary());
    }

    /**
     * Creates a run on the given side of the container boundary.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     * @param boundary         the side of the container boundary the run is on
     */
    public Adocent(ConsoleStreams streams, Path workingDirectory, ContainerBoundary boundary) {
        this.streams = streams;
        this.workingDirectory = workingDirectory;
        this.boundary = boundary;
    }

    static void main(String[] args) {
        System.exit(exitCodeOf(args));
    }

    /*
     * The one step between the argument vector and the exit code that has to reach the streams of the
     * running process. Keeping it apart from main leaves the call that ends the process, and so cannot
     * be exercised from a test, as the only statement of main.
     */
    static int exitCodeOf(String... arguments) {
        ConsoleStreams streams = new ConsoleStreams(System.out, System.err);
        Adocent adocent = new Adocent(streams, Path.of("").toAbsolutePath());
        return adocent.execute(arguments).code();
    }

    /**
     * Runs one argument vector to its exit code.
     *
     * @param arguments the argument vector as the operating system delivered it
     * @return the exit code the run produced
     */
    public ExitCode execute(String... arguments) {
        try {
            return this.completed(arguments);
        } catch (CommandLine.ParameterException | FailedRunException | UncheckedIOException exception) {
            this.streams.report(Optional.ofNullable(exception.getMessage()).orElse(UNEXPLAINED));
            return ExitCode.FAILED;
        } finally {
            this.streams.flush();
        }
    }

    private ExitCode completed(String... arguments) {
        CommandLine commandLine = new CommandLine(new CommandGrammar().specification());
        commandLine.setExpandAtFiles(false);
        this.streams.attachTo(commandLine);
        ParseResult parsed = commandLine.parseArgs(arguments);
        return Optional.ofNullable(CommandLine.executeHelpRequest(parsed))
            .map(_ -> ExitCode.COMPLETED)
            .orElseGet(() -> this.environment().performed(parsed));
    }

    private ProjectEnvironment environment() {
        return new ProjectEnvironment(this.streams, this.workingDirectory, this.boundary);
    }
}

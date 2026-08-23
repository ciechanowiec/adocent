package eu.ciechanowiec.adocent.cli;

import java.nio.file.Path;
import picocli.CommandLine.ParseResult;

/**
 * What a command is given to work with.
 *
 * <p>A request performs itself against this rather than against the process it runs in, so a test
 * gives a command real streams and a real directory of its own without touching either.
 */
public final class ProjectEnvironment {

    private static final String UNIMPLEMENTED = " is not implemented in this build";

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    /**
     * Creates the environment a command performs itself against.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     */
    public ProjectEnvironment(ConsoleStreams streams, Path workingDirectory) {
        this.streams = streams;
        this.workingDirectory = workingDirectory;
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

    /**
     * Ends a run whose command has no implementation in this build.
     *
     * <p>The diagnostic names the request and its resolved arguments, so what reaches standard error
     * shows that the argument vector was understood and only the acting on it is missing.
     *
     * @param request the request that cannot be performed yet
     */
    public void unimplemented(CommandRequest request) {
        this.streams.report(request.description() + UNIMPLEMENTED);
    }

    ExitCode performed(ParseResult parsed) {
        return new Invocation(this.workingDirectory).of(parsed).performedIn(this);
    }
}

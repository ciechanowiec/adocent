package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.UncontestedRoot;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import eu.ciechanowiec.adocent.report.Progress;
import java.nio.file.Path;
import java.time.Instant;
import picocli.CommandLine.ParseResult;

/**
 * What a command is given to work with.
 *
 * <p>A request performs itself against this rather than against the process it runs in, so a test
 * gives a command real streams and a real directory of its own without touching either.
 *
 * <p>The environment holds the moment the run began, which is what a report closes with. It is taken
 * where the environment is built rather than where a command starts working, so what a report calls
 * the length of the run is the whole wait the person sat through.
 */
public final class ProjectEnvironment {

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    private final Instant started;

    private final HostAccount account;

    /**
     * Creates the environment a command performs itself against, for the given account.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     * @param account          the account the run works for
     */
    public ProjectEnvironment(ConsoleStreams streams, Path workingDirectory, HostAccount account) {
        this.streams = streams;
        this.workingDirectory = workingDirectory;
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
     * The progress of a command, drawn while the command works. A person waiting on a lint is waiting
     * on the same thing as a person waiting on a conversion, and is told so the same way.
     */
    Progress progress(String label) {
        return this.streams.progress(label);
    }

    ExitCode performed(ParseResult parsed) {
        return this.performed(new Invocation(this.workingDirectory).of(parsed));
    }

    /*
     * The root is verified ahead of the request, so a repository adocent refuses names the reason it
     * was refused and nothing else, and a refused root costs no work on the request.
     */
    private ExitCode performed(CommandRequest request) {
        if (request.worksOnProjectRepository()) {
            new UncontestedRoot(this.workingDirectory).verified();
        }
        return request.performedIn(this);
    }
}

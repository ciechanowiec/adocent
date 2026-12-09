package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.OwnedTemporaryDirectory;
import eu.ciechanowiec.adocent.host.ResolvableNames;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import picocli.CommandLine;
import picocli.CommandLine.ParseResult;

/**
 * The entry point of adocent.
 *
 * <p>A run reads its argument vector against the closed grammar, reports the usage of a command when
 * the help option asks for it, and otherwise turns the invocation into a request. What stops the run
 * ordinarily reaches this class as a {@link FailedRunException} carrying the sentence to report, and
 * anything else at all reaches it as the throwable it is, because the exit code the operating system
 * sees has to mean the same thing either way. This is the single place the failure exit code is
 * produced, and it is why a run that does not finish writes one diagnostic to standard error and
 * nothing at all to standard output.
 */
public final class Adocent {

    private static final String UNEXPLAINED = "The run did not finish";

    private static final String UNEXPECTED = UNEXPLAINED + ": %s";

    private static final int CAUSE_DEPTH = 16;

    /*
     * The failures a run states about itself. Each one carries the sentence its diagnostic is, written
     * where what went wrong was still known, so the sentence is reported as it stands.
     */
    private static final Set<Class<? extends Throwable>> STATED = Set.of(
        CommandLine.ParameterException.class, FailedRunException.class, UncheckedIOException.class
    );

    private final ConsoleStreams streams;

    private final Path workingDirectory;

    private final ContainerBoundary boundary;

    private final HostAccount account;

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
        this(streams, workingDirectory, boundary, HostAccount.current());
    }

    /**
     * Creates a run on the given side of the container boundary, working for the given account.
     *
     * @param streams          the streams the run writes its output and its diagnostics to
     * @param workingDirectory the directory a relative path on the command line is resolved against
     * @param boundary         the side of the container boundary the run is on
     * @param account          the account the run works for
     */
    public Adocent(
        ConsoleStreams streams, Path workingDirectory, ContainerBoundary boundary, HostAccount account
    ) {
        this.streams = streams;
        this.workingDirectory = workingDirectory;
        this.boundary = boundary;
        this.account = account;
    }

    static void main(String[] args) {
        System.exit(exitCodeOf(args));
    }

    /**
     * Runs one argument vector against the streams of the running process and gives its exit code.
     *
     * <p>This is the one step between the argument vector and the exit code that has to reach the streams
     * of the running process. Keeping it apart from main leaves the call that ends the process, and so
     * cannot be exercised from a test, as the only statement of main. The lookups of the process are
     * confined first, because Java fixes where it looks names up before the first lookup and a library
     * may make one as soon as it is loaded. The temporary directory the launcher made for the run is then
     * arranged to be removed, so whatever the libraries leave in it goes with it.
     *
     * <p>{@link Bootstrap} runs it, at times through a class loader other than the one that loaded the
     * entry point itself, so it is public: a class loaded by another class loader is in another package as
     * far as the runtime is concerned.
     *
     * @param arguments the argument vector as the operating system delivered it
     * @return the exit code the run produced
     */
    public static int exitCodeOf(String... arguments) {
        ResolvableNames.confined();
        OwnedTemporaryDirectory.removedOnExit();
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
        FutureTask<ExitCode> run = new FutureTask<>(() -> this.completed(arguments));
        try {
            run.run();
            if (run.state() == Future.State.SUCCESS) {
                return run.resultNow();
            }
            this.report(run.exceptionNow());
            return ExitCode.FAILED;
        } finally {
            this.streams.flush();
        }
    }

    /*
     * What stopped the run, whatever it was. A run is stopped by things nothing about it declares: a
     * class whose static initializer fails arrives as an Error, and so does a class the archive turns
     * out not to carry. A task is what holds one of those and hands it back afterwards, which is how a
     * run reads a throwable that nothing states rather than letting it travel out of the process and
     * take the exit code with it. The task is run by the caller of the run, on the thread the run was
     * asked for on, so nothing about how a command is performed changes. A reading made on a thread of
     * its own hands back what stopped it as the cause of a CompletionException, which is unwrapped so
     * that the throwable is read as though the run had met it itself.
     *
     * A failure adocent states about itself arrives here the same way and is told apart by its type,
     * because the sentence it carries is the diagnostic and adding anything to it would say twice what
     * it already says once.
     */
    private void report(Throwable stopped) {
        Throwable raised = stopped instanceof CompletionException wrapped
            ? Optional.ofNullable(wrapped.getCause()).orElse(stopped)
            : stopped;
        this.streams.report(diagnosticOf(raised));
    }

    /*
     * A refusal by the grammar is the one failure that can say where the accepted form is written,
     * because the parser knows which command it was reading when it refused. Every other stated
     * failure is answered with its own sentence alone, since nothing here knows better than the
     * place the sentence was written what the reader should do next.
     *
     * The complaint and the clause naming that command are written on one line, because a run that
     * does not finish owes exactly one line to standard error.
     */
    private static String diagnosticOf(Throwable raised) {
        if (raised instanceof CommandLine.ParameterException refused) {
            return "%s. Run '%s --help'".formatted(
                sentenceOf(refused), refused.getCommandLine().getCommandSpec().qualifiedName(" ")
            );
        }
        return STATED.stream().anyMatch(stated -> stated.isInstance(raised))
            ? sentenceOf(raised)
            : UNEXPECTED.formatted(rootOf(raised));
    }

    private static String sentenceOf(Throwable raised) {
        return Optional.ofNullable(raised.getMessage()).orElse(UNEXPLAINED);
    }

    private ExitCode completed(String... arguments) {
        CommandLine commandLine = new CommandLine(new CommandGrammar().specification());
        commandLine.setExpandAtFiles(false);
        commandLine.setColorScheme(new UsageColors(this.streams.ansi()).scheme());
        this.streams.attachTo(commandLine);
        ParseResult parsed = commandLine.parseArgs(arguments);
        return Optional.ofNullable(CommandLine.executeHelpRequest(parsed))
            .map(_ -> ExitCode.COMPLETED)
            .orElseGet(() -> this.environment().performed(parsed));
    }

    /*
     * The deepest cause is what the diagnostic names, because the throwable a run is stopped by is
     * often a wrapper that says nothing about what happened: a class whose static initializer throws
     * arrives as an ExceptionInInitializerError carrying no message at all, and the only record of
     * the cause is underneath it. A chain is walked a fixed number of steps and settles on its own
     * once there is nothing further down, so a chain looping back on itself cannot stop the one
     * diagnostic from being written.
     */
    private static Throwable rootOf(Throwable unexpected) {
        Throwable deepest = unexpected;
        for (int depth = 0; depth < CAUSE_DEPTH; depth += 1) {
            deepest = Optional.ofNullable(deepest.getCause()).orElse(deepest);
        }
        return deepest;
    }

    private ProjectEnvironment environment() {
        return new ProjectEnvironment(this.streams, this.workingDirectory, this.boundary, this.account);
    }
}

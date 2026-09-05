package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Progress;
import eu.ciechanowiec.adocent.report.Terminal;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import picocli.CommandLine;
import picocli.CommandLine.Help.Ansi;

/**
 * The pair of streams a run writes to.
 *
 * <p>Standard output carries what a command produces and standard error carries operational
 * diagnostics, and the two never mix. The streams arrive from outside rather than being read from the
 * running process, so a test observes a run through real streams of its own.
 *
 * <p>Each stream is written the way the place it goes accepts. A report reaching a terminal carries
 * color and symbols, and the same report captured into a file carries the words alone, so a reader of
 * the file has nothing to strip. The two streams are answered for separately, because a run whose
 * output is redirected still reports to the person who started it.
 *
 * <p>What a run draws while it works is drawn on the diagnostics stream and nowhere else. What a
 * command produces is the answer of the run, and a turning line drawn into that answer would have to
 * be taken back out by whatever reads it.
 */
public final class ConsoleStreams {

    private final PrintWriter output;

    private final PrintWriter diagnostics;

    private final Terminal terminal;

    /**
     * Creates the pair from the two streams a run writes to.
     *
     * <p>How each of them is written is decided by where it goes, which is read from the environment
     * the process was started in and from the streams themselves.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError) {
        this(standardOutput, standardError, Terminal.detected());
    }

    /**
     * Creates the pair that decorates both streams or neither, as it is told.
     *
     * <p>The decision arrives from outside rather than being read from the environment, so that a
     * test states the answer it means to observe instead of inheriting the answer of the machine it
     * happens to run on.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     * @param decorated      whether both streams take color and symbols
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError, boolean decorated) {
        this(standardOutput, standardError, new Terminal(decorated, decorated));
    }

    /**
     * Creates the pair written the way the given terminal accepts.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     * @param terminal       what the place each stream goes to accepts
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError, Terminal terminal) {
        this.output = new PrintWriter(
            new OutputStreamWriter(standardOutput, StandardCharsets.UTF_8), true
        );
        this.diagnostics = new PrintWriter(
            new OutputStreamWriter(standardError, StandardCharsets.UTF_8), true
        );
        this.terminal = terminal;
    }

    /**
     * Writes one operational diagnostic to standard error.
     *
     * @param diagnostic the explanation of what stopped the run
     */
    public void report(String diagnostic) {
        Decoration decoration = this.diagnosticDecoration();
        this.diagnostics.println(decoration.failed() + decoration.red(diagnostic));
        this.diagnostics.flush();
    }

    /**
     * Writes one line of command output to standard output.
     *
     * @param line the line to write
     */
    public void write(String line) {
        this.output.println(line);
        this.output.flush();
    }

    /**
     * Gives how what a command produces is written.
     *
     * @return the decoration of standard output
     */
    public Decoration decoration() {
        return new Decoration(this.terminal.outputColored());
    }

    /**
     * Starts drawing what the run is doing, where a person is there to watch it.
     *
     * <p>A run whose diagnostics were redirected somewhere draws nothing, because a turning line is
     * drawn by erasing the line before it and a file keeps every frame it was given.
     *
     * @param label what the run is doing, named the way the person wrote it
     * @return the progress being drawn, which is stopped by closing it
     */
    public Progress progress(String label) {
        return this.terminal.diagnosticsColored()
            ? Progress.shown(this.diagnostics, label)
            : Progress.hidden();
    }

    /*
     * The usage message is written on the same streams as everything else, so it is colored on the
     * same answer rather than on the one the parsing library would read for itself. That answer is
     * read for standard output, which is where a usage message asked for by the help option goes.
     */
    Ansi ansi() {
        return this.terminal.outputColored() ? Ansi.ON : Ansi.OFF;
    }

    private Decoration diagnosticDecoration() {
        return new Decoration(this.terminal.diagnosticsColored());
    }

    void attachTo(CommandLine commandLine) {
        commandLine.setOut(this.output);
        commandLine.setErr(this.diagnostics);
    }

    void flush() {
        this.output.flush();
        this.diagnostics.flush();
    }
}

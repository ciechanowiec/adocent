package eu.ciechanowiec.adocent.cli;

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
 * <p>Coloring reaches the diagnostics alone. What a command produces is read by a program as often
 * as by a person, and the JSON of a lint run is the whole of what that run says, so nothing is ever
 * written around it. A diagnostic is read by a person looking for the one line that says why a run
 * stopped, and coloring is what separates that line from the output of whatever ran before it.
 */
public final class ConsoleStreams {

    private static final String RED = "\033[31m";

    private static final String PLAIN = "\033[0m";

    private final PrintWriter output;

    private final PrintWriter diagnostics;

    private final boolean colored;

    /**
     * Creates the pair from the two streams a run writes to.
     *
     * <p>Whether the diagnostics are colored is decided by the terminal the process was started
     * from, which is where the environment stating that answer is read.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError) {
        this(standardOutput, standardError, Ansi.AUTO.enabled());
    }

    /**
     * Creates the pair that colors its diagnostics or writes them plain, as it is told.
     *
     * <p>The decision arrives from outside rather than being read from the environment, so that a
     * test states the answer it means to observe instead of inheriting the answer of the machine it
     * happens to run on.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     * @param colored        whether a diagnostic is written with color
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError, boolean colored) {
        this.output = new PrintWriter(
            new OutputStreamWriter(standardOutput, StandardCharsets.UTF_8), true
        );
        this.diagnostics = new PrintWriter(
            new OutputStreamWriter(standardError, StandardCharsets.UTF_8), true
        );
        this.colored = colored;
    }

    /**
     * Writes one operational diagnostic to standard error.
     *
     * @param diagnostic the one-line explanation of what stopped the run
     */
    public void report(String diagnostic) {
        this.diagnostics.println(this.colored ? RED + diagnostic + PLAIN : diagnostic);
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

    void attachTo(CommandLine commandLine) {
        commandLine.setOut(this.output);
        commandLine.setErr(this.diagnostics);
    }

    void flush() {
        this.output.flush();
        this.diagnostics.flush();
    }
}

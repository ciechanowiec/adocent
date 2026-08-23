package eu.ciechanowiec.adocent.cli;

import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import picocli.CommandLine;

/**
 * The pair of streams a run writes to.
 *
 * <p>Standard output carries what a command produces and standard error carries operational
 * diagnostics, and the two never mix. The streams arrive from outside rather than being read from the
 * running process, so a test observes a run through real streams of its own.
 */
public final class ConsoleStreams {

    private final PrintWriter output;

    private final PrintWriter diagnostics;

    /**
     * Creates the pair from the two streams a run writes to.
     *
     * @param standardOutput the stream carrying what a command produces
     * @param standardError  the stream carrying operational diagnostics
     */
    public ConsoleStreams(PrintStream standardOutput, PrintStream standardError) {
        this.output = new PrintWriter(
            new OutputStreamWriter(standardOutput, StandardCharsets.UTF_8), true
        );
        this.diagnostics = new PrintWriter(
            new OutputStreamWriter(standardError, StandardCharsets.UTF_8), true
        );
    }

    /**
     * Writes one operational diagnostic to standard error.
     *
     * @param diagnostic the one-line explanation of what stopped the run
     */
    public void report(String diagnostic) {
        this.diagnostics.println(diagnostic);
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

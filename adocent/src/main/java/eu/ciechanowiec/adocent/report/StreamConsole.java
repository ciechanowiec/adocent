package eu.ciechanowiec.adocent.report;

import java.io.PrintWriter;

/**
 * The console a run writes to: standard output, standard error, and what each of them accepts.
 *
 * <p>Standard output carries what a command produces and standard error carries operational
 * diagnostics, and the two never mix. Each is written the way the place it goes accepts, so a report
 * reaching a terminal carries color and symbols and the same report captured into a file carries the
 * words alone. What a run draws while it works is drawn on standard error and nowhere else, because a
 * turning line drawn into the answer of a run would have to be taken back out by whatever reads it.
 */
public final class StreamConsole implements Console {

    private final PrintWriter output;

    private final PrintWriter diagnostics;

    private final Terminal terminal;

    /**
     * Writes to the given writers.
     *
     * @param output      the writer carrying what a command produces
     * @param diagnostics the writer carrying operational diagnostics
     * @param terminal    what the place each writer goes to accepts
     */
    public StreamConsole(PrintWriter output, PrintWriter diagnostics, Terminal terminal) {
        this.output = output;
        this.diagnostics = diagnostics;
        this.terminal = terminal;
    }

    @Override
    public void report(String diagnostic) {
        Decoration decoration = new Decoration(this.terminal.diagnosticsColored());
        this.diagnostics.println(decoration.failed() + decoration.red(legible(diagnostic)));
        this.diagnostics.flush();
    }

    /*
     * A diagnostic can quote a file of somebody the person does not trust, and a terminal obeys some
     * control characters, so each of them but the line break and the tab is written as a question mark.
     */
    private static String legible(String diagnostic) {
        return diagnostic.replaceAll("[\\p{Cc}&&[^\n\t]]", "?");
    }

    @Override
    public void write(String line) {
        this.output.println(line);
        this.output.flush();
    }

    @Override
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
    @Override
    public Progress progress(String label) {
        return this.terminal.diagnosticsColored()
            ? Progress.shown(this.diagnostics, label)
            : Progress.hidden();
    }

    /**
     * Writes out whatever either writer still holds.
     */
    public void flush() {
        this.output.flush();
        this.diagnostics.flush();
    }
}

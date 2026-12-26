package eu.ciechanowiec.adocent.report;

/**
 * Where a command writes what it produces, what stopped it, and what it is doing meanwhile.
 *
 * <p>A command that keeps running writes its report a line at a time rather than once at the end, so
 * it is handed the console itself rather than a finished report to write.
 */
public interface Console {

    /**
     * Writes one line of command output to standard output.
     *
     * @param line the line to write
     */
    void write(String line);

    /**
     * Writes one operational diagnostic to standard error.
     *
     * @param diagnostic the explanation of what went wrong
     */
    void report(String diagnostic);

    /**
     * Starts drawing what the run is doing, where a person is there to watch it.
     *
     * @param label what the run is doing
     * @return the progress being drawn, which is stopped by closing it
     */
    Progress progress(String label);

    /**
     * Gives how what a command produces is written.
     *
     * @return the decoration of standard output
     */
    Decoration decoration();
}

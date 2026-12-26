package eu.ciechanowiec.adocent.report;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The report of a preview kept current, written a line at a time while the preview lasts.
 *
 * <p>The report opens with where the preview is and how to stop it, adds one line for each update
 * and each lint as they finish, and closes with a summary once the run stops. Each line names the
 * time it happened, because the lines arrive over minutes or hours and a reader glancing at the
 * terminal asks when the preview last changed.
 *
 * @param document the document the preview shows, named the way the person wrote it
 */
public record WatchReport(String document) {

    private static final String INDENT = "  ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

    /**
     * Writes a time the way every line of the report and the preview write it.
     *
     * @param at the time to write
     * @return the hours, minutes and seconds
     */
    public static String written(LocalTime at) {
        return TIME.format(at);
    }

    /**
     * Writes what the report opens with.
     *
     * @param address    the preview address
     * @param decoration how standard output is written
     * @return the lines naming the document, the preview address, and how to stop the run
     */
    public String opened(String address, Decoration decoration) {
        return String.join(
            BREAK,
            decoration.succeeded() + decoration.green("Watching %s".formatted(this.document())),
            INDENT + "Preview at " + decoration.cyan(address),
            decoration.faint(INDENT + "Press Ctrl+C to stop")
        );
    }

    /**
     * Writes that no browser opened the preview.
     *
     * @param address    the preview address
     * @param said       the last line the launcher wrote on its error output, blank when it wrote none
     * @param decoration how standard output is written
     * @return the line asking the reader to open the address, with what the launcher said after it
     */
    public String unopened(String address, String said, Decoration decoration) {
        String reason = said.isBlank() ? "" : " (%s)".formatted(said);
        return decoration.warned() + decoration.yellow("No browser opened, so open %s in one".formatted(address))
            + reason;
    }

    /**
     * Writes that an update finished.
     *
     * @param at         when it finished
     * @param took       how long the conversion took
     * @param decoration how standard output is written
     * @return the line stating the update
     */
    public String updated(LocalTime at, Elapsed took, Decoration decoration) {
        return stamped(at, decoration) + decoration.succeeded() + "Updated in " + took.written();
    }

    /**
     * Writes that an update failed.
     *
     * @param at         when it failed
     * @param took       how long the conversion took before it failed
     * @param reason     what stopped it
     * @param decoration how standard output is written
     * @return the line stating the failure
     */
    public String failed(LocalTime at, Elapsed took, String reason, Decoration decoration) {
        return stamped(at, decoration) + decoration.failed()
            + decoration.red("Update failed after %s: %s".formatted(took.written(), reason));
    }

    /**
     * Writes that a lint finished.
     *
     * @param at         when it finished
     * @param errors     how many of its findings carry the error severity
     * @param warnings   how many of its findings carry the warning severity
     * @param decoration how standard output is written
     * @return the line counting the findings of each severity
     */
    public String linted(LocalTime at, long errors, long warnings, Decoration decoration) {
        String counted = "Lint found %s and %s".formatted(
            new Counted(errors, "error").written(), new Counted(warnings, "warning").written()
        );
        String mark = errors + warnings == 0 ? decoration.succeeded() : decoration.warned();
        return stamped(at, decoration) + mark + counted;
    }

    /**
     * Writes that a lint ended without a verdict.
     *
     * @param at         when it ended
     * @param reason     what stopped it
     * @param decoration how standard output is written
     * @return the line stating the failure
     */
    public String unlinted(LocalTime at, String reason, Decoration decoration) {
        return stamped(at, decoration) + decoration.failed() + decoration.red("Lint failed: " + reason);
    }

    /**
     * Writes the summary the report closes with.
     *
     * @param succeeded  how many updates succeeded
     * @param failed     how many updates failed
     * @param elapsed    how long the run took
     * @param decoration how standard output is written
     * @return the lines counting the updates and stating how long the run took
     */
    public String closed(long succeeded, long failed, Elapsed elapsed, Decoration decoration) {
        String stated = "Stopped watching %s after %s and %s".formatted(
            this.document(),
            new Counted(succeeded, "successful update").written(),
            new Counted(failed, "failed update").written()
        );
        return String.join(
            BREAK,
            NOTHING,
            decoration.succeeded() + decoration.green(stated),
            decoration.faint(INDENT + "Watch took %s".formatted(elapsed.written()))
        );
    }

    private static String stamped(LocalTime at, Decoration decoration) {
        return INDENT + decoration.faint(written(at)) + " ";
    }
}

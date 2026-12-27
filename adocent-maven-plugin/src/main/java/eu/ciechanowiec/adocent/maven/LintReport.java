package eu.ciechanowiec.adocent.maven;

import org.apache.maven.plugin.logging.Log;

/**
 * How the lint of one document ended.
 *
 * <p>A lint that finished with errors and a Java process that could not start the application both end
 * with the exit code 1. A finished lint always writes its report to standard output. A run that did
 * not finish writes nothing there, and {@link ApplicationProcess} keeps what Java itself says out of it, so the
 * report is what tells the two apart.
 *
 * @param document the path of the document, as the build names it
 * @param ending   how the process ended
 */
record LintReport(String document, ProcessEnding ending) {

    private static final int ERROR_FINDINGS = 1;

    /**
     * Whether the lint finished and found an error.
     *
     * @return whether the document has an error
     */
    boolean faulty() {
        return this.ending().code() == ERROR_FINDINGS && !this.ending().output().isBlank();
    }

    /**
     * Whether the lint did not finish, so nothing is known about the document.
     *
     * @return whether the run ended without a result
     */
    boolean unfinished() {
        return !this.ending().completed() && !this.faulty();
    }

    /**
     * Writes everything the process wrote to the log of the build.
     *
     * <p>What makes the build fail is written as an error, because a quiet build shows nothing less.
     *
     * @param log the log of the build
     */
    void loggedTo(Log log) {
        this.ending().output().lines().forEach(this.faulty() ? log::error : log::info);
        this.ending().diagnostics().lines().forEach(this.unfinished() ? log::error : log::warn);
    }
}

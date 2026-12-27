package eu.ciechanowiec.adocent.maven;

import org.apache.maven.plugin.logging.Log;

/**
 * How a process of the application ended.
 *
 * @param code        the exit code
 * @param output      what the process wrote to standard output
 * @param diagnostics what the process wrote to standard error
 */
record ProcessEnding(int code, String output, String diagnostics) {

    private static final int COMPLETED = 0;

    boolean completed() {
        return this.code() == COMPLETED;
    }

    /**
     * Writes everything the process wrote to the log of the build.
     *
     * <p>What makes the build fail is written as an error, because a quiet build shows nothing less.
     *
     * @param log the log of the build
     */
    void loggedTo(Log log) {
        this.output().lines().forEach(log::info);
        this.diagnostics().lines().forEach(this.completed() ? log::warn : log::error);
    }
}

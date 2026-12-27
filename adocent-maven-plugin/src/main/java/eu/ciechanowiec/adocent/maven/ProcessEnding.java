package eu.ciechanowiec.adocent.maven;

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
}

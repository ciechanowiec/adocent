package eu.ciechanowiec.adocent.cli;

/**
 * The exit code a public command returns to the operating system.
 *
 * <p>The three values are the whole scheme, shared by every command. They are declared here and
 * nowhere else, so no other part of adocent writes an exit code as a number.
 */
public enum ExitCode {

    /**
     * The public command completed.
     */
    COMPLETED(0),

    /**
     * Linting completed and found at least one finding of error severity.
     */
    ERROR_FINDINGS(1),

    /**
     * The run did not finish. A run ending this way writes no bytes to standard output and one
     * operational diagnostic to standard error.
     */
    FAILED(2);

    private final int code;

    ExitCode(int code) {
        this.code = code;
    }

    /**
     * Gives the numeric value the operating system receives.
     *
     * @return the numeric exit code
     */
    public int code() {
        return this.code;
    }
}

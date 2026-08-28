package eu.ciechanowiec.adocent.cli;

import java.util.Arrays;
import java.util.Optional;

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
     * Reads the exit code a container returned as the exit code of the run.
     *
     * <p>The copy of adocent inside the container returns one of these three values, so a value that
     * carries the returned code is the verdict the container reached and is passed on unchanged. A
     * code no value carries did not come from adocent at all: it comes from the container runtime,
     * and it means the run did not finish.
     *
     * @param code the exit code the container returned
     * @return the value carrying that code, or {@link #FAILED} when no value carries it
     */
    public static ExitCode of(int code) {
        return carrying(code).orElse(FAILED);
    }

    /**
     * Reads which value carries a numeric code, if any does.
     *
     * <p>This is separate from {@link #of(int)} because passing an unrecognized code on as a failure
     * and knowing that it was unrecognized are two different needs. A run that only clamped the code
     * would return the failure exit code with nothing said, and the specification owes an operational
     * diagnostic to every run that ends that way.
     *
     * @param code the numeric exit code
     * @return the value carrying that code, or an empty result when no value carries it
     */
    public static Optional<ExitCode> carrying(int code) {
        return Arrays.stream(values())
            .filter(candidate -> candidate.code() == code)
            .findFirst();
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

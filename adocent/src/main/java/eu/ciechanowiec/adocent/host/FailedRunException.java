package eu.ciechanowiec.adocent.host;

import java.io.Serial;

/**
 * The signal that a run did not finish.
 *
 * <p>Every cause of the failure exit code raises this, whether the argument vector fell outside the
 * public command grammar, a path failed project path safety, or the command itself could not do its
 * job. The run reports the message it carries as its single line on standard error.
 */
public final class FailedRunException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a failure carrying the operational diagnostic the run reports.
     *
     * @param diagnostic the one-line explanation of what stopped the run
     */
    public FailedRunException(String diagnostic) {
        super(diagnostic);
    }

    /**
     * Creates a failure carrying the diagnostic and the lower-level failure behind it.
     *
     * <p>The run still reports the diagnostic alone, so the cause changes nothing a user sees. It is
     * kept because an exception that discards what it was raised from loses the only record of it.
     *
     * @param diagnostic the one-line explanation of what stopped the run
     * @param cause      the failure that made the run stop
     */
    public FailedRunException(String diagnostic, Throwable cause) {
        super(diagnostic, cause);
    }
}

package eu.ciechanowiec.adocent.host;

/**
 * The signal that a run did not finish.
 *
 * <p>Every cause of the failure exit code raises this, whether the argument vector fell outside the
 * public command grammar, a path failed project path safety, or the command itself could not do its
 * job. The run reports the message it carries as its single line on standard error.
 */
public final class FailedRunException extends RuntimeException {

    /**
     * Creates a failure carrying the operational diagnostic the run reports.
     *
     * @param diagnostic the one-line explanation of what stopped the run
     */
    public FailedRunException(String diagnostic) {
        super(diagnostic);
    }
}

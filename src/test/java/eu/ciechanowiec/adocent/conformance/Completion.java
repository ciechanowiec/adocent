package eu.ciechanowiec.adocent.conformance;

import eu.ciechanowiec.adocent.cli.ExitCode;

/**
 * What one run of a command left behind.
 *
 * @param code        the exit code the run ended with
 * @param output      everything the run wrote to its standard output
 * @param diagnostics everything the run wrote to its diagnostics
 */
record Completion(ExitCode code, String output, String diagnostics) {

    /**
     * Says whether the run reached a verdict rather than giving up on the way to one.
     *
     * <p>A command that completed and a lint run that found errors are both finished runs, and they
     * are the two codes the end-to-end reading accepts. The third code says the run did not finish.
     *
     * @return whether the run ended with the completed code or the error-findings code
     */
    boolean finished() {
        return this.code() != ExitCode.FAILED;
    }

    /**
     * Says what the run wrote, on both streams, for a reading that failed to report itself with.
     *
     * @return the output and the diagnostics of the run, one after the other
     */
    String written() {
        return "%s%n%s".formatted(this.output(), this.diagnostics());
    }
}

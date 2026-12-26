package eu.ciechanowiec.adocent.cli;

import java.util.Arrays;

/**
 * What one run of a command left behind.
 *
 * @param code        the exit code the run ended with
 * @param output      everything the run wrote to its standard output
 * @param diagnostics everything the run wrote to its diagnostics
 */
public record Outcome(ExitCode code, String output, String diagnostics) {

    /**
     * Reads what a process of the archive left behind, with the exit code the operating system reported.
     *
     * <p>A code no value of the scheme carries did not come from adocent: the runtime ended the process
     * on its own, as it does for one killed for running out of memory. Such a run did not finish, so it
     * is read as the failure exit code.
     *
     * @param code        the exit code the process ended with
     * @param output      everything the process wrote to its standard output
     * @param diagnostics everything the process wrote to its standard error
     * @return what the run left behind
     */
    public static Outcome exited(int code, String output, String diagnostics) {
        ExitCode read = Arrays.stream(ExitCode.values())
            .filter(candidate -> candidate.code() == code)
            .findFirst()
            .orElse(ExitCode.FAILED);
        return new Outcome(read, output, diagnostics);
    }

    public boolean silentOnStandardOutput() {
        return this.output().isEmpty();
    }

    public long diagnosticLines() {
        return this.diagnostics().lines().count();
    }

    /**
     * Says whether the run reached a verdict rather than giving up on the way to one.
     *
     * <p>A command that completed and a lint run that found errors are both finished runs, and they
     * are the two codes the end-to-end reading accepts. The third code says the run did not finish.
     *
     * @return whether the run ended with the completed code or the error-findings code
     */
    public boolean finished() {
        return this.code() != ExitCode.FAILED;
    }

    /**
     * Says what the run wrote, on both streams, for a reading that failed to report itself with.
     *
     * @return the output and the diagnostics of the run, one after the other
     */
    public String written() {
        return "%s%n%s".formatted(this.output(), this.diagnostics());
    }
}

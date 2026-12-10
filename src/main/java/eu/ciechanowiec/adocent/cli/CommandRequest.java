package eu.ciechanowiec.adocent.cli;

/**
 * What the person who ran adocent asked for, stated without reference to how they wrote it.
 *
 * <p>The command-line parsing library produces one of these and then plays no further part. The
 * arguments a request carries are already resolved: a path arrived through Git repository discovery
 * and project path safety before the request existed, so a request that exists is a request adocent
 * is allowed to act on.
 */
public sealed interface CommandRequest
    permits InitRequest, LintRequest, ConvertRequest, WatchRequest, RulesRequest, CompletionRequest, UsageRequest {

    /**
     * Describes the request the way the person wrote it, with its arguments resolved.
     *
     * @return the command and its resolved arguments, for an operational diagnostic
     */
    String description();

    /**
     * Performs the request against the environment the run supplies.
     *
     * @param environment what the command is given to work with
     * @return the exit code the command produced
     */
    ExitCode performedIn(ProjectEnvironment environment);

    /**
     * States whether the request works on the project repository it was run in.
     *
     * <p>A request that does is asked about the state of the repository root before it is performed. A
     * request that does not carries everything it answers with, and is left alone. The answer is given
     * here rather than read off the arguments a request happens to hold, so a request added later is
     * asked the same question as the rest and is covered unless it states otherwise.
     *
     * @return whether the request reads or writes the repository it was run in
     */
    default boolean worksOnProjectRepository() {
        return true;
    }

    /**
     * Names what the run is doing while it is doing it.
     *
     * @return what a person watching the run is told it is waiting for
     */
    String label();
}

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
    permits InitRequest, LintRequest, ConvertRequest, RulesRequest, RuleApiRequest, RuleCreateRequest,
    VersionRequest {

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
}

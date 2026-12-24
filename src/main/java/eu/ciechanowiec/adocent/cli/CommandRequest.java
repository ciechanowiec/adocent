package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.Optional;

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
     * Finds the project the request works on.
     *
     * <p>A request that works on one is asked about the state of the project root before it is
     * performed. A request that works on none carries everything it answers with, and is left alone. The
     * answer given here is the project around the working directory, so a request added later is covered
     * unless it states otherwise. A request naming a document works on the project of that document,
     * which need not be the one around the working directory.
     *
     * @param workingDirectory the directory the run was started in
     * @return the project the request reads or writes, or an empty result when there is none
     */
    default Optional<ProjectRepository> project(Path workingDirectory) {
        return ProjectRepository.discoveredFrom(workingDirectory);
    }

    /**
     * Names what the run is doing while it is doing it.
     *
     * @return what a person watching the run is told it is waiting for
     */
    String label();
}

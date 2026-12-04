package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerCommand;
import eu.ciechanowiec.adocent.container.RuntimeSupply;
import eu.ciechanowiec.adocent.report.Decoration;
import eu.ciechanowiec.adocent.report.Elapsed;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * What the person who ran adocent asked for, stated without reference to how they wrote it.
 *
 * <p>The command-line parsing library produces one of these and then plays no further part. The
 * arguments a request carries are already resolved: a path arrived through Git repository discovery
 * and project path safety before the request existed, so a request that exists is a request adocent
 * is allowed to act on.
 *
 * <p>A request states in one place whether it belongs inside the runtime image. Performing it and
 * stating it as a container command are two views of the same request, which is what lets a host run
 * hand it over unchanged and a run inside the image perform it.
 *
 * <p>A request also states how what it produced is shown. Performing a request produces a machine
 * answer, and showing that answer to a person is a second step, so the same request shows the answer
 * of a run it performed itself and the answer of a run the runtime image performed for it. That is
 * what lets the report be decided on the host, which is the only side of the boundary that can know
 * whether a person is reading.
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
     * States this request the way the copy of adocent inside the runtime image receives it.
     *
     * @return the container command this request becomes, or an empty result when the command belongs
     *         on the host
     */
    default Optional<ContainerCommand> containerCommand() {
        return Optional.empty();
    }

    /**
     * States what the request needs from where it runs, beyond what the host account already has.
     *
     * <p>This is asked of a request that states a container command or starts a container of its own,
     * and the request crosses for what it needs and the side it is on does not supply. The answer is
     * everything a container run supplies unless a request states otherwise, so a request added later
     * keeps crossing for the whole of the image until it states that it needs less.
     *
     * @return what performing the request needs
     */
    default Set<RuntimeSupply> needs() {
        return EnumSet.allOf(RuntimeSupply.class);
    }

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
     * Shows what the request produced to the person who asked for it.
     *
     * <p>A request that produces text a person reads as it stands shows it unchanged, which is what
     * this answers with unless a request states otherwise.
     *
     * @param produced   the machine answer the request produced
     * @param elapsed    how long the run took
     * @param decoration how the stream the answer goes to is written
     * @return what to write to standard output, or nothing at all when there is nothing to show
     */
    default String presented(String produced, Elapsed elapsed, Decoration decoration) {
        return produced;
    }

    /**
     * Names what the run is doing while it is doing it.
     *
     * @return what a person watching the run is told it is waiting for
     */
    String label();
}

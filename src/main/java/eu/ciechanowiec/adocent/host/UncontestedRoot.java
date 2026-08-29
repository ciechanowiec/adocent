package eu.ciechanowiec.adocent.host;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/**
 * The preflight that every command working on a project repository passes before anything else.
 *
 * <p>A repository root carrying one of a small set of paths is a root whose prose is governed from
 * somewhere else as well, and two governors over one body of prose disagree about it sooner or later.
 * Which of them the author meant is theirs to settle rather than adocent's, so a run that meets one of
 * those paths stops and names it instead of governing prose that something else claims too.
 *
 * @param workingDirectory the directory the run starts from, used to find the project repository
 */
public record UncontestedRoot(Path workingDirectory) {

    /*
     * The order is the reporting order. A root carrying both paths is named by the first of them, so
     * the diagnostic written for a given root is the same diagnostic every time it is run against.
     */
    private static final List<String> REFUSED = List.of(".vale", "vale.ini");

    /**
     * Verifies that the project repository root carries none of the refused paths.
     *
     * <p>A working directory belonging to no Git repository has no root to read, and passes here. A
     * command that goes on to require a repository states the absence of one on its own, and this
     * preflight leaves that diagnostic to it.
     *
     * @throws FailedRunException when the project repository root carries a refused path
     */
    public void verified() {
        ProjectRepository.discoveredFrom(this.workingDirectory())
            .ifPresent(UncontestedRoot::refusedIn);
    }

    private static void refusedIn(ProjectRepository repository) {
        REFUSED.stream()
            .filter(relative -> occupied(repository.root().resolve(relative)))
            .findFirst()
            .ifPresent(UncontestedRoot::refuse);
    }

    /*
     * What occupies the path settles nothing, so the path is not read for its type. A directory, a
     * regular file and a symbolic link are refused alike, because the same configuration is carried
     * under any of them and a check reading the type would let it back in under another. The link is
     * not followed either, so a link naming nothing still occupies the path it is written at.
     */
    private static boolean occupied(Path path) {
        return Files.exists(path, LinkOption.NOFOLLOW_LINKS);
    }

    /*
     * The path is named as it is written under the root rather than in full, the way a controlled file
     * is named. It is a fixed name resolved directly under the root, so it leaves no repository and
     * passes through no symbolic link on the way, and project path safety has nothing to add to it.
     * Asking for that safety here would report a refused path that is itself a symbolic link as a path
     * safety problem, which names something other than what is wrong with the repository.
     */
    private static void refuse(String relative) {
        throw new FailedRunException(
            ("The project repository root holds %s, which adocent does not run beside. "
                + "Remove it and run adocent again").formatted(relative)
        );
    }
}

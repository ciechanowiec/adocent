package eu.ciechanowiec.adocent.host.guarded.ignore;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;

/**
 * A pattern of the ignore guarantee whose probe Git does not ignore, beside what Git decided about it.
 *
 * <p>A probe re-included by a {@code .gitignore} further down than the project's own is decided below
 * the project root, where a pattern appended to the project's file does not reach.
 *
 * @param pattern  the pattern of the guarantee and its probe
 * @param decision what Git answered about the probe
 */
public record UnmetPattern(IgnoredPattern pattern, IgnoreDecision decision) {

    private static final String GIT_DIRECTORY = ".git";

    String source() {
        return this.decision().source();
    }

    String line() {
        return this.decision().line();
    }

    /*
     * Git names the source relative to the top directory of its repository, which the project root may
     * lie below.
     */
    boolean decidedBelowRootOf(ProjectRepository repository) {
        Path source = Path.of(this.source());
        Path file = repository.top().resolve(source);
        boolean inTree = !source.isAbsolute() && !source.startsWith(GIT_DIRECTORY);
        boolean below = file.startsWith(repository.root()) && !repository.root().equals(file.getParent());
        return inTree && below && source.endsWith(IgnoredPaths.FILE) && this.decision().reincludes();
    }
}

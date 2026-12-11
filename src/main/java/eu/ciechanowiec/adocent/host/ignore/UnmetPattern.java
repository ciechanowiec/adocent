package eu.ciechanowiec.adocent.host.ignore;

import java.nio.file.Path;

/**
 * A pattern of the ignore guarantee whose probe Git does not ignore, beside what Git decided about it.
 *
 * <p>A probe re-included by a {@code .gitignore} other than the root one is decided below the root,
 * where a pattern appended to the root file does not reach.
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

    boolean decidedBelowRoot() {
        Path source = Path.of(this.source());
        boolean inTree = !source.isAbsolute() && !source.startsWith(GIT_DIRECTORY);
        boolean nested = inTree && source.getNameCount() > 1 && source.endsWith(IgnoredPaths.FILE);
        return nested && this.decision().reincludes();
    }
}

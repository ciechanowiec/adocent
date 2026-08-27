package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Finding;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Every archived source of one document that version control does not pin.
 *
 * <p>The check is one thing written once, because the two rules that report it differ only in what
 * state the document itself is in. A source the repository does not track is pinned to nothing at
 * all. A source the repository tracks but whose bytes it has not recorded is pinned to bytes that
 * can still change under the citation, which the reader has no way to see.
 *
 * <p>A source whose file is not there is passed over, because the rule about the archive reports
 * that already and one absence should not be reported twice.
 *
 * @param reading the document and the project its sources are archived in
 * @param git     what version control says about that project
 */
record PinnedSources(SourceReading reading, GitState git) {

    /**
     * Finds every archived source the repository leaves unpinned.
     *
     * @return the findings, each placed at the field naming the archived copy
     */
    List<Finding> findings() {
        return this.reading()
            .archived()
            .stream()
            .filter(entry -> this.reading().file(entry).isPresent())
            .flatMap(entry -> this.checked(entry).stream())
            .toList();
    }

    private Optional<Finding> checked(BibliographyEntry entry) {
        return this.reading().named(entry).flatMap(path -> this.objected(entry, path));
    }

    private Optional<Finding> objected(BibliographyEntry entry, String written) {
        Path path = Path.of(written);
        if (this.git().tracked(path)) {
            return this.git().clean(path)
                ? Optional.empty()
                : Optional.of(this.found(entry, uncommitted(written)));
        }
        return Optional.of(this.found(entry, untracked(written)));
    }

    private Finding found(BibliographyEntry entry, String message) {
        return this.reading().found(entry, SourceReading.ARCHIVE, message);
    }

    private static String untracked(String path) {
        return ("The archived source \"%s\" is not tracked by Git, so the citation is pinned to no "
            + "committed bytes").formatted(path);
    }

    private static String uncommitted(String path) {
        return ("The archived source \"%s\" carries bytes Git has not recorded, so the citation is "
            + "pinned to bytes that can still change").formatted(path);
    }
}

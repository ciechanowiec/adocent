package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Finding;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
 * <p>The repository is asked about every source at once and the entries are then read against its
 * answer, because each question it is asked costs a reading of the whole index, and the answer
 * about one source is the same whether it was asked alone or beside the others.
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
        List<Archived> archived = this.archived();
        Set<String> tracked = this.git().tracked(archived.stream().map(Archived::key).toList());
        Set<String> unclean = this.git().unclean(
            archived.stream().map(Archived::key).filter(tracked::contains).toList()
        );
        return archived.stream()
            .flatMap(source -> this.objected(source, tracked, unclean).stream())
            .toList();
    }

    private List<Archived> archived() {
        return this.reading()
            .archived()
            .stream()
            .filter(entry -> this.reading().file(entry).isPresent())
            .flatMap(entry -> this.reading().named(entry).map(written -> new Archived(entry, written)).stream())
            .toList();
    }

    private Optional<Finding> objected(Archived source, Set<String> tracked, Set<String> unclean) {
        if (!tracked.contains(source.key())) {
            return Optional.of(this.found(source.entry(), untracked(source.written())));
        }
        return unclean.contains(source.key())
            ? Optional.of(this.found(source.entry(), uncommitted(source.written())))
            : Optional.empty();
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

    /*
     * The repository writes a path in its normalized form, so an entry is read against the
     * repository under that form of the path it wrote, while the finding still names the path as
     * the entry wrote it.
     */
    private record Archived(BibliographyEntry entry, String written) {

        String key() {
            return Path.of(this.written()).normalize().toString();
        }
    }
}

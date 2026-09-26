package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import java.util.List;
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
 * answer, using one resolved commit and bounded groups, because the answer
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
        Set<String> pinned = this.git().pinned(archived.stream().map(Archived::key).toList());
        return archived.stream()
            .filter(source -> !pinned.contains(source.key()))
            .map(source -> this.found(source.entry(), uncommitted(source.written())))
            .toList();
    }

    private List<Archived> archived() {
        return this.reading()
            .archived()
            .stream()
            .flatMap(
                entry -> this.reading().file(entry)
                    .map(
                        file -> new Archived(
                            entry, this.reading().named(entry).orElseThrow(),
                            this.reading().repository().root().relativize(file).toString()
                        )
                    ).stream()
            )
            .toList();
    }

    private Finding found(BibliographyEntry entry, String message) {
        return this.reading().found(entry, SourceReading.ARCHIVE, message);
    }

    private static String uncommitted(String path) {
        return ("The archived source \"%s\" is absent from the assessed commit, has staged changes, "
            + "or differs from its committed bytes").formatted(path);
    }

    /*
     * The repository writes a path in its normalized form, so an entry is read against the
     * repository under that form of the path it wrote, while the finding still names the path as
     * the entry wrote it.
     */
    private record Archived(BibliographyEntry entry, String written, String key) {
    }
}

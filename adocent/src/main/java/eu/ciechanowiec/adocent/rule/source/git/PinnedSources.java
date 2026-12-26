package eu.ciechanowiec.adocent.rule.source.git;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;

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
public record PinnedSources(SourceReading reading, GitState git) {

    /**
     * Separates repairable line endings from other unfinished archive pinning.
     *
     * @param mode the assessed standing of the document dependencies
     * @return both kinds of findings, placed at the fields naming the archived copies
     */
    public GitAnswer answer(GitMode mode) {
        List<Archived> archived = this.archived();
        Map<String, GitFileState> states = this.git().assessed(archived.stream().map(Archived::key).toList());
        List<Finding> unpinned = archived.stream()
            .filter(source -> states.getOrDefault(source.key(), GitFileState.ABSENT).unpinned())
            .map(source -> this.found(source.entry(), SourceMessage.UNPINNED, source.written()))
            .toList();
        List<Finding> endings = archived.stream()
            .filter(source -> states.getOrDefault(source.key(), GitFileState.ABSENT).bytes() == GitBytes.LINE_ENDINGS)
            .map(source -> this.found(source.entry(), SourceMessage.LINE_ENDINGS, source.written()))
            .toList();
        return new GitAnswer(mode, this.git().commit(), unpinned, endings);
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
            ).toList();
    }

    private Finding found(BibliographyEntry entry, SourceMessage message, String path) {
        return this.reading().found(
            entry, SourceReading.ARCHIVE,
            WordingCatalog.carried().formatted(message, this.reading().document().language(), path)
        );
    }

    /*
     * The repository writes a path in its normalized form, so an entry is read against the
     * repository under that form of the path it wrote, while the finding still names the path as
     * the entry wrote it.
     */
    private record Archived(BibliographyEntry entry, String written, String key) {
    }
}

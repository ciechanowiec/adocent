package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The defects one required document fragment can be written with.
 *
 * <p>Every rule about a required fragment asks the same three questions of it: whether the document
 * writes it at the place it belongs, whether the document writes it there unchanged, and whether the
 * document writes it anywhere else as well. Only the place the fragment belongs differs between them, so the place
 * is passed in and the questions are answered once here.
 *
 * <p>Where a finding is reported follows the specification: a fragment written somewhere it does not
 * belong is reported at its own first line, a fragment written at the right place but changed is
 * reported at the first line it differs on, and a fragment the document does not write at all is
 * reported at the place the caller names for it.
 *
 * @param block the fragment matched against the lines of the document
 * @param key   the name the configuration carries the fragment under
 */
record RequiredFragment(FragmentBlock block, String key, Language language) {

    /**
     * Gives every defect the document writes the fragment with.
     *
     * @param start  the zero-based position the fragment belongs at
     * @param absent the line a missing fragment is reported at
     * @return the findings, empty when the document writes the fragment once, at that position,
     *         unchanged
     */
    List<Finding> defects(int start, DocumentElement absent) {
        List<Integer> found = this.block().occurrences();
        return found.isEmpty() ? this.changes(start, absent) : this.placed(found, start);
    }

    /**
     * Gives the defect the document writes the fragment with at one position, its place aside.
     *
     * @param start  the zero-based position the fragment is matched from
     * @param absent the line a missing fragment is reported at
     * @return the finding, or nothing when the document writes the fragment unchanged from there
     */
    List<Finding> changes(int start, DocumentElement absent) {
        return this.block().difference(start).stream()
            .mapToObj(at -> at == 0 ? this.missing(absent) : this.differs(start, at, absent))
            .toList();
    }

    /**
     * Raises the finding for a fragment the document writes more than once.
     *
     * @param line the first line of the copy the finding is about
     * @return the finding, placed at that line
     */
    Finding repeated(DocumentElement line) {
        return Finding.at(line, this.said(StructureMessage.FRAGMENT_REPEATED));
    }

    /**
     * Raises the finding for a fragment the document writes somewhere it does not belong.
     *
     * @param line the first line of the copy the finding is about
     * @return the finding, placed at that line
     */
    Finding misplaced(DocumentElement line) {
        return Finding.at(line, this.said(StructureMessage.FRAGMENT_MISPLACED));
    }

    /**
     * Raises the finding for a fragment the document does not write.
     *
     * @param absent the line the finding is reported at
     * @return the finding, placed at that line
     */
    Finding missing(DocumentElement absent) {
        return Finding.at(absent, this.said(StructureMessage.FRAGMENT_MISSING));
    }

    private List<Finding> placed(Collection<Integer> found, int start) {
        boolean anchored = found.contains(start);
        return found.stream()
            .filter(at -> at != start)
            .map(at -> this.displaced(at, anchored))
            .toList();
    }

    private Finding displaced(int at, boolean anchored) {
        SourceLine line = this.line(at).orElseGet(this.block()::last);
        return anchored ? this.repeated(line) : this.misplaced(line);
    }

    private Finding differs(int start, int at, DocumentElement absent) {
        return this.line(start + at)
            .map(line -> this.changed(line, this.block().lines().get(at)))
            .orElseGet(() -> this.missing(absent));
    }

    private Finding changed(DocumentElement line, String required) {
        return Finding.at(
            line, WordingCatalog.carried().formatted(
                StructureMessage.FRAGMENT_CHANGED, this.language(), this.key(), required
            )
        );
    }

    private String said(StructureMessage message) {
        return WordingCatalog.carried().formatted(message, this.language(), this.key());
    }

    private Optional<SourceLine> line(int index) {
        DocumentSource source = this.block().source();
        return index >= 0 && index < source.count()
            ? Optional.of(source.at(index + 1))
            : Optional.empty();
    }
}

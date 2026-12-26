package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitationBody;
import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One footnote macro as the citation rules read it.
 *
 * <p>A footnote is a citation footnote when its body opens with a reference to the bibliography,
 * after the inference prefix where the body carries one. A footnote that opens with anything else is
 * an ordinary footnote and no rule of this group restricts it, so the distinction is drawn once here
 * rather than in each rule.
 *
 * <p>The claim segment is the text the footnote marker covers: from the preceding marker, sentence boundary
 * or paragraph boundary up to the marker itself, across wrapped source lines. That is the citation scope the
 * guideline fixes, and it is what a rule comparing a claim against its quotes reads.
 *
 * @param source     the expanded sources retaining original file positions
 * @param start      the zero-based offset of the macro in the expanded sources
 * @param identifier the identifier the footnote declares or reuses
 * @param body       the text between the brackets of the macro
 * @param bodyStart  the zero-based offset of that text in the expanded sources
 * @param claim      the claim segment in the column-preserving author-wording view
 * @param citation   whether its opening reference resolves to a bibliography entry
 */
public record CitedFootnote(
    SourceFragment source, int start, String identifier, String body, int bodyStart, String claim, boolean citation
) {

    /**
     * Says whether the footnote reuses a footnote defined earlier.
     *
     * @return whether the macro was written with an empty pair of brackets
     */
    public boolean reuse() {
        return this.body().isEmpty();
    }

    /**
     * Says whether the footnote cites sources of its own rather than the premises of an inference.
     *
     * <p>The question is asked this way round because a footnote that declares its claim an
     * inference is left out of every reading the rules make of the citations of a document.
     *
     * @return whether the body opens with anything but the inference prefix
     */
    boolean direct() {
        return WordingCatalog.carried().prefix(MarkerWording.INFERENCE, this.body().stripLeading()).isEmpty();
    }

    /**
     * Resolves a citation reuse only against an earlier definition in expanded source order.
     *
     * @param definitions the first named definitions, including ordinary notes
     * @return this citation or its earlier citation definition
     */
    Optional<CitedFootnote> resolved(Map<String, CitedFootnote> definitions) {
        return (this.reuse() ? Optional.ofNullable(definitions.get(this.identifier()))
            .filter(definition -> definition.start() < this.start()) : Optional.of(this))
            .filter(CitedFootnote::citation);
    }

    /**
     * Gives the zero-based offset where the claim segment starts in the expanded source.
     *
     * @return the marker offset minus the length-preserving claim segment
     */
    int claimStart() {
        return this.start() - this.claim().length();
    }

    /**
     * Gives the source items the body of the footnote is written as.
     *
     * @return the items, in the order they are written
     */
    public List<CitedItem> items() {
        return items(this.body(), this.bodyStart());
    }

    /**
     * Reads the original source items of a citation body at the given expanded offset.
     *
     * @param body      the original body text
     * @param bodyStart its offset in the source being read
     * @return the items with quotation spans protected from separator splitting
     */
    public static List<CitedItem> items(String body, int bodyStart) {
        return new CitationBody(body, bodyStart).items();
    }

    /**
     * Raises a finding placed at the footnote macro itself.
     *
     * @param message what the rule objects to
     * @return the finding, placed at the column the macro was written at
     */
    public Finding found(String message) {
        return this.found(message, this.start(), 1);
    }

    /**
     * Raises a finding placed at a stretch of the expanded source carrying the footnote.
     *
     * @param message what the rule objects to
     * @param offset  the zero-based expanded offset the stretch starts at
     * @param length  how many characters the stretch covers
     * @return the finding, placed at the columns that stretch covers
     */
    public Finding found(String message, int offset, int length) {
        return new Finding(
            this.source().spanOf(offset, offset + length),
            message,
            Optional.empty()
        );
    }
}

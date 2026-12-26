package eu.ciechanowiec.adocent.document.bibliography;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclaration;
import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.Optional;

/**
 * A recognized source-item occurrence, whether or not its declaration can resolve.
 *
 * @param source      the expanded document retaining its original locations
 * @param position    the one-based position of this encounter in that document
 * @param declaration the written declaration, including malformed candidates
 * @param ownership   the native ownership assessment, absent for a source-only reading
 */
public record BibliographyItem(
    DocumentSource source, int position, AnchorDeclaration declaration, Optional<SourceRecord> ownership
) {

    private static final String MARKER = ".";

    /**
     * Retains construction of source-only candidates.
     *
     * @param source      the expanded sources
     * @param position    the candidate's expanded position
     * @param declaration the written declaration
     */
    public BibliographyItem(DocumentSource source, int position, AnchorDeclaration declaration) {
        this(source, position, declaration, Optional.empty());
    }

    /**
     * Reads the declaration candidate on one single-dot item without assigning section ownership.
     *
     * @param source   the expanded sources containing the occurrence
     * @param position its one-based expanded position
     * @return the candidate, when the item opens with a double-bracket occurrence
     */
    static Optional<BibliographyItem> at(DocumentSource source, int position) {
        SourceLine line = source.at(position);
        if (!line.text().startsWith(MARKER)) {
            return Optional.empty();
        }
        return new AnchorDeclarations(line).all().stream()
            .filter(
                declaration -> MARKER.equals(line.text().substring(0, declaration.span().startColumn() - 1).strip())
            ).findFirst().map(declaration -> new BibliographyItem(source, position, declaration));
    }

    /**
     * Gives the original item location without using it as an encounter identifier.
     *
     * @return the whole item line's original span
     */
    public SourceSpan span() {
        return this.line().span();
    }

    /**
     * Gives the existing public source-line element used to locate structural findings.
     *
     * @return this encounter's original source line
     */
    public SourceLine line() {
        return this.source().at(this.position());
    }

    /**
     * Gives the recognized field run attached to this specific encounter.
     *
     * @return the existing field reader at this expanded position
     */
    public EntryBlock block() {
        return new EntryBlock(this.source(), this.position(), this.ownership());
    }

    /**
     * Gives the trimmed label used by structural bibliography checks.
     *
     * @return the label, empty for missing and blank values
     */
    public String label() {
        return this.declaration().labelText();
    }

    /**
     * Gives the item wording following the complete declaration.
     *
     * @return the remaining written item text
     */
    public String text() {
        return this.source().at(this.position()).text().substring(this.declaration().span().endColumn()).strip();
    }
}

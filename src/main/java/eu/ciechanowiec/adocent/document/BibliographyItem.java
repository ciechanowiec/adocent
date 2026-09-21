package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;

/**
 * A recognized source-item occurrence, whether or not its declaration can resolve.
 *
 * @param source      the expanded document retaining its original locations
 * @param position    the one-based position of this encounter in that document
 * @param declaration the written declaration, including malformed candidates
 */
public record BibliographyItem(DocumentSource source, int position, AnchorDeclaration declaration) {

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
        return new EntryBlock(this.source(), this.position());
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

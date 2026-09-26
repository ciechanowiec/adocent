package eu.ciechanowiec.adocent.facts;

/**
 * Anything of a document that a finding can be raised against.
 *
 * <p>Every element of the model carries the place in the AsciiDoc sources it was written at, which
 * is the whole of what raising a finding needs: a rule hands the element it objected to, and adocent
 * reads the location off it. The set of elements is closed, because the model is the model adocent
 * parses and a project repository adds nothing to it. The smallest element is a {@link Word}.
 */
public sealed interface DocumentElement
    permits Anchor, BibliographyEntry, Block, Document, Footnote, ListItem, Paragraph, Reference,
    Section, Sentence, SourceLine, TableCell, Word {

    /**
     * Gives the place in the sources this element was written at.
     *
     * @return the span of the element
     */
    SourceSpan span();
}

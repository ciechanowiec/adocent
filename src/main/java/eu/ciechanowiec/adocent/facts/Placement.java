package eu.ciechanowiec.adocent.facts;

/**
 * Where a sentence of the document is written.
 *
 * <p>A rule about wording often treats prose differently by where it stands: a heading is not a
 * sentence of the body, a table cell continues the header of its column, and a bibliography entry
 * states where a claim came from rather than making one. The placement settles that once, so a rule
 * reads it rather than working it out from the spans of other elements.
 */
public enum Placement {

    /**
     * Prose standing in the body of the document, an admonition or a quotation among it.
     */
    BODY,
    /**
     * Prose written in a list item, on the line of the item or in a block attached to it.
     */
    LIST_ITEM,
    /**
     * Prose written in a table cell that is not also written in a list item.
     */
    TABLE_CELL,
    /**
     * Prose written inside the brackets of a footnote.
     */
    FOOTNOTE,
    /**
     * The wording of a section heading.
     */
    HEADING,
    /**
     * An entry of the bibliography, whose metadata is not author wording and yields no word.
     */
    BIBLIOGRAPHY
}

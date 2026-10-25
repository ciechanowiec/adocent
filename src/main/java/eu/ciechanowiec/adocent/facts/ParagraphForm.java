package eu.ciechanowiec.adocent.facts;

/**
 * The native role of a piece of body prose that sets how its source lines are read.
 *
 * <p>Most prose is an ordinary paragraph, whose source lines the renderer joins. A block title is
 * established by the native parser as a title rather than by its wording, and a verse renders each
 * of its source lines as a line of its own, so a rule about the shape of a paragraph tells the
 * three apart.
 */
public enum ParagraphForm {

    /**
     * A paragraph, an admonition paragraph, a quotation paragraph, the text of a list item or of a
     * table cell, whose source lines the renderer joins.
     */
    PROSE,

    /**
     * The title of a block, established as one by the native parser.
     */
    BLOCK_TITLE,

    /**
     * A verse, whose source lines are the lines it renders as.
     */
    VERSE
}

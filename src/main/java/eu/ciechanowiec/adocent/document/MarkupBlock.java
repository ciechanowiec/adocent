package eu.ciechanowiec.adocent.document;

/**
 * What a delimited block does to the lines written inside it.
 *
 * <p>A markup rule judges notation, and notation only means what it says where the document reads it
 * as notation. The same asterisk is emphasis in a paragraph, a literal character in a listing, and
 * nothing at all in a comment, so every markup rule starts by asking which of those a line is.
 */
public enum MarkupBlock {

    /**
     * A line the document reads as markup of its own.
     */
    PROSE,

    /**
     * A line of a listing block, shown as the source code it is.
     */
    LISTING,

    /**
     * A line of a literal block, shown exactly as written.
     */
    LITERAL,

    /**
     * A line of a comment, which no reader ever reads.
     */
    COMMENT,

    /**
     * A line of a passthrough block, handed to the backend untouched.
     */
    PASSTHROUGH;

    /**
     * Says whether a block shows its lines as the verbatim content of a block.
     *
     * @return whether the lines are content a reader reads as shown rather than as markup
     */
    public boolean verbatim() {
        return this == LISTING || this == LITERAL;
    }
}

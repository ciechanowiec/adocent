package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * One block of the document, as the writer reads it out of DocBook.
 *
 * <p>A block writes itself into a body as the elements of the body it consists of: paragraphs,
 * bookmark starts and ends, and whatever else a body holds. Families of DocBook elements beyond
 * prose add blocks of their own by implementing this.
 */
public interface Block {

    /**
     * Writes the block into a body.
     *
     * @param body the body to write into, with the paragraph look the block stands inside
     */
    void written(Body body);

    /**
     * Gives the block as plain text, the way document properties carry text.
     *
     * @return the text of the block, without any formatting
     */
    String text();
}

package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * One piece of the running text of a paragraph, as the writer reads it out of DocBook.
 *
 * <p>The pieces are the ones a DOCX writer has always been handed: words, the spaces and breaks
 * between them, formatting around them, code, links, notes and bookmarks. How a piece is written
 * decides how the text of a paragraph is split into runs, which several corrections depend on.
 */
public interface Inline {

    /**
     * Writes the piece into the runs of the paragraph it stands in.
     *
     * @param runs the runs being written, with the formatting the piece stands inside
     */
    void written(Runs runs);

    /**
     * Gives the piece as plain text, the way document properties carry text.
     *
     * @return the text of the piece, without any formatting
     */
    String text();
}

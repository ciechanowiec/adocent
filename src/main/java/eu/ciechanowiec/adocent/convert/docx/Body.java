package eu.ciechanowiec.adocent.convert.docx;

import java.util.List;

/**
 * Where blocks are written: the elements written so far, and the look of the paragraphs written next.
 *
 * <p>A body is a view of the one writing of a document, so whatever a block numbers or registers
 * there is numbered and registered once for the whole document, wherever the block is written.
 *
 * @param writing the writing of the document the body belongs to
 * @param output  the elements written into the body so far, one element of the body each
 * @param look    the look of the paragraphs written next
 */
record Body(Writing writing, List<String> output, ParagraphLook look) {

    /**
     * Writes one element of the body.
     *
     * @param markup the element
     */
    void element(String markup) {
        this.output().add(markup);
    }

    /**
     * Gives the same body, written into other elements.
     *
     * @param other the elements to write into
     * @return the body writing there
     */
    Body into(List<String> other) {
        return new Body(this.writing(), other, this.look());
    }

    /**
     * Gives the same body, with its paragraphs set in a style.
     *
     * @param style the paragraph style
     * @return the body setting its paragraphs in that style
     */
    Body styled(String style) {
        return new Body(this.writing(), this.output(), this.look().styled(style));
    }

    /**
     * Writes blocks, one after another.
     *
     * @param blocks the blocks
     */
    void written(List<Block> blocks) {
        blocks.forEach(block -> block.written(this));
    }
}

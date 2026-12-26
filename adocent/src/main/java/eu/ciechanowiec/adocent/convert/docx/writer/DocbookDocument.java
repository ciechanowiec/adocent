package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import java.util.List;

/**
 * A DocBook document as the writer reads it: its head, and the blocks of its body with every section
 * gathered under its heading.
 *
 * @param head   what the head of the document says
 * @param blocks the blocks of the body
 */
record DocbookDocument(Head head, List<Block> blocks) {

    /**
     * Copies the blocks so that the document holds what it was given and nothing reaches them after.
     */
    DocbookDocument {
        blocks = List.copyOf(blocks);
    }
}

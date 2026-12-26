package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One item of a bulleted or numbered list.
 *
 * <p>The blocks of the item are written numbered by it, so its first paragraph carries the marker.
 * An item that opens with another list opens with an empty paragraph without paragraph semantics
 * that carries the marker, so that the marker stands above the list rather than nowhere. An item
 * that holds nothing writes nothing.
 *
 * @param blocks the blocks of the item
 */
public record ListItem(List<Block> blocks) {

    /**
     * Copies the blocks so that the item holds what it was given and nothing reaches them after.
     */
    public ListItem {
        blocks = List.copyOf(blocks);
    }

    /**
     * Writes the item into a body that numbers its paragraphs by it.
     *
     * @param body the body of the item
     */
    void written(Body body) {
        if (!this.blocks().isEmpty() && this.blocks().getFirst() instanceof MarkedList) {
            new Paragraph(Inlines.empty(), true).written(body);
        }
        body.written(this.blocks());
    }

    /**
     * Gives the item as plain text.
     *
     * @return the text of its blocks, without any formatting
     */
    String text() {
        return this.blocks().stream().map(Block::text).collect(Collectors.joining());
    }
}

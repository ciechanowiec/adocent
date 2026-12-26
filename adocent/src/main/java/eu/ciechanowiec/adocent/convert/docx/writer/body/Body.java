package eu.ciechanowiec.adocent.convert.docx.writer.body;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ItemNumbering;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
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
@SuppressFBWarnings(
    justification = "A body writes into the elements the writing collects, so it shares them rather than copying them",
    value = "EI_EXPOSE_REP"
)
public record Body(Writing writing, WrittenMarkup output, ParagraphLook look) {

    /**
     * Writes one element of the body.
     *
     * @param markup the element
     */
    public void element(String markup) {
        this.output().add(markup);
    }

    /**
     * Gives the same body, written into other elements.
     *
     * @param other the elements to write into
     * @return the body writing there
     */
    public Body into(WrittenMarkup other) {
        return new Body(this.writing(), other, this.look());
    }

    /**
     * Gives the same body, with its paragraphs set in a style.
     *
     * @param style the paragraph style
     * @return the body setting its paragraphs in that style
     */
    public Body styled(String style) {
        return new Body(this.writing(), this.output(), this.look().styled(style));
    }

    /**
     * Gives the same body, with one more paragraph property beyond the style, such as an alignment.
     *
     * @param property the element of the paragraph properties
     * @return the body writing its paragraphs with that property, written before the ones around it
     */
    Body adjusted(String property) {
        return new Body(this.writing(), this.output(), this.look().adjusted(property));
    }

    /**
     * Gives the same body, with its paragraphs numbered by a list item.
     *
     * @param item the numbering of the item
     * @return the body numbering its paragraphs by that item
     */
    public Body numbered(ItemNumbering item) {
        return new Body(this.writing(), this.output(), this.look().numbered(item));
    }

    /**
     * Gives the same body, taken out of the list item around it.
     *
     * @return the body numbering its paragraphs by no item
     */
    Body unnumbered() {
        return new Body(this.writing(), this.output(), this.look().unnumbered());
    }

    /**
     * Writes blocks, one after another, with an empty paragraph between two tables that meet, which
     * a word processor would otherwise join into one table.
     *
     * @param blocks the blocks
     */
    public void written(List<Block> blocks) {
        for (int index = 0; index < blocks.size(); index++) {
            if (index > 0 && blocks.get(index - 1) instanceof Table && blocks.get(index) instanceof Table) {
                this.element(Table.SEPARATOR);
            }
            blocks.get(index).written(this);
        }
    }
}

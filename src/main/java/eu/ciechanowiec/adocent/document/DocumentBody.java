package eu.ciechanowiec.adocent.document;

import java.util.List;

/**
 * Everything of a document that the parsed tree yields, gathered kind by kind.
 *
 * <p>The five collections are five readings of one tree rather than five parses, and each of them is
 * in the order the document writes it. A paragraph written in a table cell or on the line of a list
 * item is a paragraph here as much as one standing on its own, so a rule about prose reads all of the
 * prose from one place.
 *
 * @param sections   the top-level sections, each carrying its own subsections
 * @param paragraphs every paragraph of body prose, wherever it is written
 * @param listItems  every list item, each naming its siblings and carrying its continuations
 * @param blocks     every listing and literal block
 * @param cells      every table cell
 */
public record DocumentBody(
    List<Section> sections,
    List<Paragraph> paragraphs,
    List<ListItem> listItems,
    List<Block> blocks,
    List<TableCell> cells
) {

    /**
     * Copies every collection so that the body stays the body the parse produced.
     */
    public DocumentBody {
        sections = List.copyOf(sections);
        paragraphs = List.copyOf(paragraphs);
        listItems = List.copyOf(listItems);
        blocks = List.copyOf(blocks);
        cells = List.copyOf(cells);
    }

    /**
     * Gives the blocks a diagram may be drawn in.
     *
     * <p>A diagram is drawn in a literal block. A listing block carries code or output rather than a
     * drawing, which is why the specification exempts it from every rule about a diagram.
     *
     * @return the literal blocks, in the order they are written
     */
    public List<Block> diagrams() {
        return this.blocks().stream().filter(block -> block.kind() == BlockKind.LITERAL).toList();
    }
}

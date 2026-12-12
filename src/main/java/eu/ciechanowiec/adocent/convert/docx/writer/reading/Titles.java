package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The titles of the blocks that write theirs as a paragraph of their own, above what they hold.
 *
 * <p>A title is a paragraph without paragraph semantics, so inside a list it is set compact. A title
 * that holds nothing once trimmed writes no paragraph. A titled block is kept together under its
 * identifier with its title, and an untitled one carries its identifier only where it always does.
 */
@UtilityClass
final class Titles {

    private static final String TITLE = "title";

    /**
     * Reads the title of an element.
     *
     * @param element the element
     * @param reading the reading of the document
     * @return the title, or nothing when the element has none or one that holds nothing
     */
    static Optional<Paragraph> of(Element element, Reading reading) {
        return Nodes.child(element, TITLE).map(title -> reading.inlines(title).trimmed())
            .filter(title -> !title.isEmpty()).map(title -> new Paragraph(title, true));
    }

    /**
     * Frames a block with the title of its element, kept together under the identifier of the
     * element, where the element has a title.
     *
     * @param element the element
     * @param reading the reading of the document
     * @param block   the block the element stands for
     * @return the block under its title, or the block alone, without the identifier, when the element
     *         has no title
     */
    static Block framed(Element element, Reading reading, Block block) {
        return of(element, reading).<Block>map(title -> new Division(Nodes.identity(element), List.of(title, block)))
            .orElse(block);
    }

    /**
     * Keeps blocks together with the title of the element they belong to, under its identifier.
     *
     * @param element the element
     * @param reading the reading of the document
     * @param blocks  what the element holds
     * @return the title and the blocks, kept together under the identifier of the element
     */
    static Division titled(Element element, Reading reading, List<Block> blocks) {
        List<Block> titled = new ArrayList<>();
        of(element, reading).ifPresent(titled::add);
        titled.addAll(blocks);
        return new Division(Nodes.identity(element), titled);
    }
}

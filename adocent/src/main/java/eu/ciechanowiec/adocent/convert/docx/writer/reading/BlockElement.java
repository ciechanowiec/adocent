package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import java.util.List;
import org.w3c.dom.Element;

/**
 * The reading of one DocBook element that stands between blocks.
 *
 * <p>A family of elements registers its readings in {@link Vocabulary}, under the local names of the
 * elements. A reading may give any number of blocks, none among them, and reads what the element
 * holds through the reading it is handed.
 */
@FunctionalInterface
public interface BlockElement {

    /**
     * Reads one element.
     *
     * @param element the element
     * @param reading the reading of the document, which reads what the element holds
     * @return the blocks the element stands for
     */
    List<Block> blocks(Element element, Reading reading);
}

package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.content.CodeBlock;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that hold code: program listings and screens.
 *
 * <p>Each is read as a block of code in the language it names, if any. The code is the whole text the
 * element holds, whatever is nested in it, so a link, an emphasis or a callout inside code is read as
 * its text alone. A block that carries an identifier is kept under it.
 */
@UtilityClass
final class CodeElements {

    private static final String LANGUAGE = "language";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement code = (element, _) -> code(element);
        return Map.ofEntries(
            Map.entry("programlisting", code),
            Map.entry("screen", code)
        );
    }

    private static List<Block> code(Element element) {
        Block block = new CodeBlock(element.getTextContent(), Nodes.attribute(element, LANGUAGE));
        return List.of(new Division(Nodes.identity(element), List.of(block)));
    }
}

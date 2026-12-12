package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Heading;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements of a bibliography.
 *
 * <p>A bibliography is read as a heading at the outermost place of the outline, wherever it stands,
 * followed by what it holds, so it gathers the blocks after it into its section as any heading does,
 * and the sections after it stand further out. A bibliography without a title has a heading that
 * holds nothing. A division of a bibliography is read as a section when it has a title, and is left
 * out together with everything it holds when it has none. An entry
 * of a bibliography is read as a paragraph, in which a miscellaneous part stands as a paragraph of
 * its own, and a set of parts of an entry as the text it holds, without its title.
 */
@UtilityClass
final class BibliographyElements {

    private static final String TITLE = "title";

    /**
     * Gives the readings of the elements that stand between blocks.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement paragraphs = (element, reading) -> reading.paragraphs(element);
        return Map.ofEntries(
            Map.entry("bibliography", (element, reading) -> headed(element, reading, reading.outline().restarted())),
            Map.entry("bibliodiv", BibliographyElements::division),
            Map.entry("bibliomixed", paragraphs),
            Map.entry("bibliomisc", paragraphs)
        );
    }

    /**
     * Gives the readings of the elements that stand in running text.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.of("bibliomset", BibliographyElements::parts);
    }

    private static List<Block> division(Element element, Reading reading) {
        return Nodes.child(element, TITLE).isPresent() ? headed(element, reading, reading.outline().entered())
            : List.of();
    }

    private static List<Block> headed(Element element, Reading reading, int level) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Heading(Outline.heading(level), Nodes.identity(element), title(element, reading)));
        blocks.addAll(reading.blocks(element));
        reading.outline().left(level);
        return blocks;
    }

    private static Inlines title(Element element, Reading reading) {
        return Nodes.child(element, TITLE).map(title -> reading.inlines(title).trimmed()).orElseGet(Inlines::empty);
    }

    private static Inlines parts(Element element, Reading reading) {
        return Nodes.children(element).stream()
            .filter(node -> !(node instanceof Element child && TITLE.equals(child.getLocalName())))
            .map(node -> reading.inline(node, element)).reduce(Inlines.empty(), Inlines::plus);
    }
}

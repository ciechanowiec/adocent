package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Formatted;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Blockquote;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements of prose: paragraphs, formal paragraphs, free-standing
 * headings and abstracts.
 *
 * <p>A paragraph whose running text holds blocks is read as the paragraphs between them and the
 * blocks themselves, and a paragraph that holds nothing once trimmed is no paragraph at all. A formal
 * paragraph is read as its title, a plain paragraph of its own, followed by its paragraphs, kept
 * together under its identifier. A free-standing heading is a paragraph of strong text and no
 * heading of the document. An abstract standing in the body is read as a block quotation, without
 * its title.
 */
@UtilityClass
final class ProseElements {

    private static final String TITLE = "title";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement paragraph = (element, reading) -> reading.paragraphs(element);
        return Map.ofEntries(
            Map.entry("simpara", paragraph),
            Map.entry("para", paragraph),
            Map.entry("formalpara", ProseElements::formal),
            Map.entry("bridgehead", ProseElements::bridge),
            Map.entry("abstract", (element, reading) -> List.of(new Blockquote(reading.blocks(element))))
        );
    }

    private static List<Block> formal(Element element, Reading reading) {
        List<Block> blocks = new ArrayList<>();
        Nodes.child(element, TITLE).map(title -> reading.inlines(title).trimmed())
            .filter(title -> !title.isEmpty())
            .ifPresent(title -> blocks.add(new Paragraph(title, true)));
        blocks.addAll(reading.blocks(element));
        return List.of(new Division(Nodes.identity(element), blocks));
    }

    private static List<Block> bridge(Element element, Reading reading) {
        Inlines strong = Inlines.of(new Formatted(Formatting.STRONG, reading.inlines(element).trimmed()));
        return List.of(new Paragraph(strong, false));
    }
}

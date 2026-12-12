package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Blockquote;
import eu.ciechanowiec.adocent.convert.docx.writer.content.MonospacedLayout;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * The readings of the DocBook elements of quotations, verses and other text laid out line by line.
 *
 * <p>A block quotation and an epigraph are read as what they hold, followed by their attribution as
 * a paragraph of its own that opens with an em dash and a space and holds the attribution as it
 * stands, spaces at its ends included. A titled block quotation is kept together with its title under
 * its identifier, while an untitled one and an epigraph carry no identifier. Text laid out line by
 * line is a paragraph whose lines are read as they stand, and a layout that holds nothing is no
 * paragraph at all. Monospaced text laid out line by line is read as its whole text, without the line
 * ends at either end. The title of a cited work is read as the text it holds.
 */
@UtilityClass
final class QuotationElements {

    private static final String ATTRIBUTION = "attribution";

    private static final String CLASS = "class";

    private static final String MONOSPACED = "monospaced";

    private static final char DASH = 0x2014;

    private static final Pattern ENDS = Pattern.compile("\\A\\n+|\\n+\\z");

    /**
     * Gives the readings of the elements that stand between blocks.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        return Map.ofEntries(
            Map.entry(
                "blockquote", (element, reading) -> List.of(
                    Titles.framed(element, reading, quotation(element, reading))
                )
            ),
            Map.entry("epigraph", (element, reading) -> List.of(quotation(element, reading))),
            Map.entry("literallayout", QuotationElements::layout)
        );
    }

    /**
     * Gives the readings of the elements that stand in running text.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.of("citetitle", (element, reading) -> reading.inlines(element));
    }

    private static Blockquote quotation(Element element, Reading reading) {
        List<Block> blocks = new ArrayList<>();
        for (Node node : Nodes.children(element)) {
            if (!(node instanceof Element child && ATTRIBUTION.equals(child.getLocalName()))) {
                blocks.addAll(reading.block(node, element));
            }
        }
        Nodes.child(element, ATTRIBUTION).ifPresent(
            attribution -> blocks.add(
                new Paragraph(Inlines.of(new Characters(DASH + " ")).plus(reading.inlines(attribution)), false)
            )
        );
        return new Blockquote(blocks);
    }

    private static List<Block> layout(Element element, Reading reading) {
        if (Nodes.attribute(element, CLASS).filter(MONOSPACED::equals).isPresent()) {
            String text = ENDS.matcher(element.getTextContent()).replaceAll("");
            return List.of(new MonospacedLayout(Nodes.identity(element), Arrays.asList(text.split("\n", -1))));
        }
        Inlines lines = reading.literal().inlines(element);
        return lines.isEmpty() ? List.of() : List.of(new Paragraph(lines, false));
    }
}

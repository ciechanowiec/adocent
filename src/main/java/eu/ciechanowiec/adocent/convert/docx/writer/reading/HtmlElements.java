package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.Text;

/**
 * The readings of the HTML elements a passthrough of the source carries into the DocBook, such as a
 * raw block of HTML or HTML passed through inside a paragraph.
 *
 * <p>An HTML element is no DocBook element, so none of them is written as what it means in HTML: only
 * the text it holds is kept. Between blocks, what an element holds is read as blocks rather than as
 * running text. Each stretch of its text is a paragraph without paragraph semantics of its own,
 * trimmed, and a stretch that holds nothing once trimmed is no paragraph at all. An element in it that
 * stands between blocks is read as such, and one that stands in running text alone is read the same
 * way as the element holding it, its formatting lost, so an element holding no text, such as a line
 * break or a picture, writes nothing. In running text, every element but the paragraph is read as the
 * running text it holds, and a paragraph stands apart from the text around it. Anything else stops the
 * conversion as it does anywhere.
 */
@UtilityClass
final class HtmlElements {

    private static final String PARAGRAPH = "p";

    private static final Set<String> NAMES = Set.of(
        "a", "abbr", "aside", "audio", "b", "big", "br", "button", "canvas", "center", "cite", "data", "dd",
        "del", "details", "dfn", "div", "dl", "dt", "em", "embed", "fieldset", "figcaption", "font", "footer",
        "form", "h1", "h2", "h3", "h4", "h5", "h6", "header", "hr", "i", "iframe", "img", "input", "ins", "kbd",
        "label", "legend", "li", "main", "mark", "nav", "noscript", "ol", PARAGRAPH, "picture", "pre", "q", "s",
        "samp", "script", "select", "small", "source", "span", "strike", "strong", "style", "sub", "summary",
        "sup", "textarea", "time", "tt", "u", "ul", "var", "video", "wbr"
    );

    /**
     * Gives the readings of the family that stand between blocks.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        return NAMES.stream().collect(Collectors.toMap(Function.identity(), _ -> HtmlElements::loose));
    }

    /**
     * Gives the readings of the family that stand in running text.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        InlineElement held = (element, reading) -> reading.inlines(element);
        return NAMES.stream().filter(name -> !PARAGRAPH.equals(name))
            .collect(Collectors.toMap(Function.identity(), _ -> held));
    }

    private static List<Block> loose(Element parent, Reading reading) {
        List<Block> blocks = new ArrayList<>();
        for (Node node : Nodes.children(parent)) {
            blocks.addAll(loose(node, parent, reading));
        }
        return blocks;
    }

    private static List<Block> loose(Node node, Element parent, Reading reading) {
        if (node instanceof Text text) {
            return stretch(text);
        }
        return node instanceof Element inner && runningOnly(inner, reading) ? loose(inner, reading)
            : reading.block(node, parent);
    }

    /*
     * Whether an element is read only as running text, never as a block.
     */
    private static boolean runningOnly(Element element, Reading reading) {
        return reading.vocabulary().block(element.getLocalName()).isEmpty()
            && reading.vocabulary().inline(element.getLocalName()).isPresent();
    }

    private static List<Block> stretch(Text text) {
        Inlines content = TextTokens.of(text.getData()).trimmed();
        return content.isEmpty() ? List.of() : List.of(new Paragraph(content, true));
    }
}

package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.Text;

/**
 * The readings of the HTML elements a passthrough block of the source carries into the DocBook.
 *
 * <p>An HTML paragraph is no DocBook element, so what it holds is read as blocks rather than as
 * running text. Each stretch of its text is a paragraph without paragraph semantics of its own,
 * trimmed, and a stretch that holds nothing once trimmed is no paragraph at all. An element in it that
 * stands between blocks is read as such, and one that stands in running text is read the same way as
 * the paragraph, its formatting lost. Anything else stops the conversion as it does anywhere.
 */
@UtilityClass
final class HtmlElements {

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        return Map.of("p", HtmlElements::loose);
    }

    private static List<Block> loose(Element element, Reading reading) {
        List<Block> blocks = new ArrayList<>();
        for (Node node : Nodes.children(element)) {
            blocks.addAll(loose(node, element, reading));
        }
        return blocks;
    }

    private static List<Block> loose(Node node, Element parent, Reading reading) {
        return switch (node) {
            case Text text -> stretch(text);
            case Element inner when reading.vocabulary().block(inner.getLocalName()).isEmpty()
                && reading.vocabulary().inline(inner.getLocalName()).isPresent() -> loose(inner, reading);
            case null, default -> reading.block(node, parent);
        };
    }

    private static List<Block> stretch(Text text) {
        Inlines content = TextTokens.of(text.getData()).trimmed();
        return content.isEmpty() ? List.of() : List.of(new Paragraph(content, true));
    }
}

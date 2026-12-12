package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.LineBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.content.VerbatimText;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.ProcessingInstruction;
import org.w3c.dom.Text;

/**
 * The reading of one DocBook document, at one place in it.
 *
 * <p>Every element is read through the vocabulary, and an element the vocabulary has no reading for
 * stops the conversion with an error naming it, rather than being dropped. A title is never read as
 * a block of its own, because the element it titles reads it. Between blocks, nothing but whitespace
 * may stand as text, and the only processing instructions read are the line break, which stands in running text,
 * and the ones that mark what the conversion already took care of, which are passed over.
 *
 * @param vocabulary the readings of the elements
 * @param targets    the identified elements of the document
 * @param outline    how far in among the sections the reading stands, shared by every place of it
 * @param quotes     how many quotations the place stands inside
 * @param verbatim   whether the text of the place is read as it stands, line by line, rather than as
 *                   running text whose spaces a reader may break lines at
 */
public record Reading(Vocabulary vocabulary, Targets targets, Outline outline, int quotes, boolean verbatim) {

    private static final String TITLE = "title";

    /**
     * Starts the reading of a document at its root.
     *
     * @param vocabulary the readings of the elements
     * @param targets    the identified elements of the document
     * @return the reading of the document
     */
    public static Reading of(Vocabulary vocabulary, Targets targets) {
        return new Reading(vocabulary, targets, new Outline(), 0, false);
    }

    /**
     * Gives the reading one quotation further in.
     *
     * @return the reading inside a quotation
     */
    Reading quoted() {
        return new Reading(this.vocabulary(), this.targets(), this.outline(), this.quotes() + 1, this.verbatim());
    }

    /**
     * Gives the reading that reads text as it stands, such as the lines of a verse.
     *
     * @return the reading of text as it stands
     */
    Reading literal() {
        return new Reading(this.vocabulary(), this.targets(), this.outline(), this.quotes(), true);
    }

    /**
     * Reads every node an element holds as blocks, except its title.
     *
     * @param parent the element
     * @return the blocks
     */
    public List<Block> blocks(Element parent) {
        List<Block> blocks = new ArrayList<>();
        Nodes.children(parent).forEach(node -> blocks.addAll(this.block(node, parent)));
        return blocks;
    }

    /**
     * Reads one node standing between blocks.
     *
     * @param node   the node
     * @param parent the element holding it
     * @return the blocks it stands for
     */
    public List<Block> block(Node node, Element parent) {
        return switch (node) {
            case Element element when TITLE.equals(element.getLocalName()) -> List.of();
            case Element element -> this.vocabulary().block(element.getLocalName())
                .orElseThrow(() -> unsupported(element, parent)).blocks(element, this);
            case Text text when text.getData().isBlank() -> List.of();
            case ProcessingInstruction instruction when Instructions.passed(instruction) -> List.of();
            case null, default -> throw unexpected(node, parent);
        };
    }

    /**
     * Reads every node an element holds as running text.
     *
     * @param parent the element
     * @return the running text
     */
    public Inlines inlines(Element parent) {
        return Nodes.children(parent).stream().map(node -> this.inline(node, parent))
            .reduce(Inlines.empty(), Inlines::plus);
    }

    /**
     * Reads one node standing in running text.
     *
     * @param node   the node
     * @param parent the element holding it
     * @return the running text it stands for
     */
    Inlines inline(Node node, Element parent) {
        return switch (node) {
            case Element element -> this.vocabulary().inline(element.getLocalName())
                .orElseThrow(() -> unsupported(element, parent)).inlines(element, this);
            case Text text -> this.verbatim() ? VerbatimText.of(text.getData()) : TextTokens.of(text.getData());
            case ProcessingInstruction instruction when Instructions.broken(instruction) -> Inlines.of(new LineBreak());
            case ProcessingInstruction instruction when Instructions.passed(instruction) -> Inlines.empty();
            case null, default -> throw unexpected(node, parent);
        };
    }

    /**
     * Reads an element whose running text may hold blocks, as a paragraph does.
     *
     * <p>Each stretch of running text between the blocks is a paragraph of its own, and a stretch that
     * holds nothing once trimmed is no paragraph at all.
     *
     * @param parent the element
     * @return the paragraphs and blocks it holds, in order
     */
    List<Block> paragraphs(Element parent) {
        return this.paragraphs(parent, false);
    }

    /**
     * Reads an element whose running text may hold blocks, either as a paragraph does or as a table
     * cell does, whose running text is a plain paragraph rather than one with paragraph semantics.
     *
     * @param parent the element
     * @param plain  whether each stretch of running text is a plain paragraph
     * @return the paragraphs and blocks it holds, in order
     */
    List<Block> paragraphs(Element parent, boolean plain) {
        List<Block> blocks = new ArrayList<>();
        List<Node> pending = new ArrayList<>();
        for (Node node : Nodes.children(parent)) {
            if (this.standsApart(node)) {
                blocks.addAll(this.paragraph(pending, parent, plain));
                pending.clear();
                blocks.addAll(this.block(node, parent));
            } else {
                pending.add(node);
            }
        }
        blocks.addAll(this.paragraph(pending, parent, plain));
        return blocks;
    }

    private boolean standsApart(Node node) {
        return node instanceof Element element && this.vocabulary().block(element.getLocalName()).isPresent()
            && this.vocabulary().inline(element.getLocalName()).isEmpty();
    }

    private List<Block> paragraph(List<Node> nodes, Element parent, boolean plain) {
        Inlines content = nodes.stream().map(node -> this.inline(node, parent))
            .reduce(Inlines.empty(), Inlines::plus).trimmed();
        return content.isEmpty() ? List.of() : List.of(new Paragraph(content, plain));
    }

    /**
     * Gives the error that stops the conversion at an element the writer cannot read where it stands.
     *
     * @param element the element
     * @param parent  the element holding it
     * @return the error naming both
     */
    static FailedRunException unsupported(Element element, Element parent) {
        return new FailedRunException(
            "The DOCX writer cannot convert the DocBook element <%s> inside <%s>"
                .formatted(element.getLocalName(), parent.getLocalName())
        );
    }

    private static FailedRunException unexpected(Node node, Element parent) {
        return new FailedRunException(
            "The DOCX writer cannot convert the DocBook %s inside <%s>"
                .formatted(Instructions.described(node), parent.getLocalName())
        );
    }
}

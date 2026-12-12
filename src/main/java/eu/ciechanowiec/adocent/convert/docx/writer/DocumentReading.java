package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.reading.Reading;
import eu.ciechanowiec.adocent.convert.docx.writer.reading.Targets;
import eu.ciechanowiec.adocent.convert.docx.writer.reading.Vocabulary;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Set;
import org.w3c.dom.Element;

/**
 * The reading of one whole DocBook document, from its root.
 *
 * <p>The head is read from the information block of the root. An abstract standing directly in the
 * root is read as a block quotation where it stands, and is the abstract of the document as well
 * when the head has none.
 *
 * @param root the element the document consists of
 */
record DocumentReading(Element root) {

    private static final Set<String> ROOTS = Set.of("article", "book");

    private static final String INFO = "info";

    /**
     * Reads the document.
     *
     * @return the document, as the writer reads it
     */
    DocbookDocument document() {
        if (!ROOTS.contains(this.root().getLocalName())) {
            throw new FailedRunException(
                "The DOCX writer cannot convert a DocBook document whose root is <%s>"
                    .formatted(this.root().getLocalName())
            );
        }
        Reading reading = Reading.of(Vocabulary.docbook(), Targets.of(this.root()));
        Head head = Nodes.child(this.root(), INFO).map(info -> new HeadReading(reading).head(info))
            .orElseGet(Head::empty);
        Head summarized = Nodes.child(this.root(), "abstract").map(summary -> head.summarized(reading.blocks(summary)))
            .orElse(head);
        List<Block> blocks = Nodes.children(this.root()).stream()
            .filter(node -> !(node instanceof Element element && INFO.equals(element.getLocalName())))
            .flatMap(node -> reading.block(node, this.root()).stream()).toList();
        return new DocbookDocument(summarized, Sections.gathered(blocks));
    }
}

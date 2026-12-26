package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Footnote;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.CrossReference;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Group;
import eu.ciechanowiec.adocent.convert.docx.writer.content.IndexTerm;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Link;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Map;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that refer to something: links, cross references, anchors,
 * footnotes and index entries.
 *
 * <p>A link without text reads as its address, and a link to a place in the document as the number
 * sign and the identifier of the place. A cross reference reads as the text its target is referred to
 * by. An anchor is a bookmark around no text. A footnote is read as the blocks it holds. A second
 * reference to a footnote already given reads as nothing, and an index entry as an entry that writes
 * nothing.
 */
@UtilityClass
final class ReferenceElements {

    private static final String INTERNAL = "#";

    private static final String LINKEND = "linkend";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.ofEntries(
            Map.entry("link", ReferenceElements::link),
            Map.entry("xref", ReferenceElements::reference),
            Map.entry("anchor", (element, _) -> Inlines.of(new Group(Nodes.identity(element), Inlines.empty()))),
            Map.entry("footnote", (element, reading) -> Inlines.of(new Footnote(reading.blocks(element)))),
            Map.entry("footnoteref", (_, _) -> Inlines.empty()),
            Map.entry("indexterm", (_, _) -> Inlines.of(new IndexTerm()))
        );
    }

    private static Inlines link(Element element, Reading reading) {
        String target = Nodes.address(element)
            .or(() -> Nodes.attribute(element, LINKEND).map(INTERNAL::concat))
            .orElseThrow(
                () -> new FailedRunException("The DocBook holds a <link> that names neither an address nor a target")
            );
        Inlines content = reading.inlines(element);
        return Inlines.of(new Link(target, content.isEmpty() ? TextTokens.of(target) : content));
    }

    private static Inlines reference(Element element, Reading reading) {
        String identity = Nodes.attribute(element, LINKEND).orElseThrow(
            () -> new FailedRunException("The DocBook holds an <xref> that names no target")
        );
        Optional<Element> target = reading.targets().target(identity);
        return Inlines.of(new Link(INTERNAL + identity, CrossReference.text(target)));
    }
}

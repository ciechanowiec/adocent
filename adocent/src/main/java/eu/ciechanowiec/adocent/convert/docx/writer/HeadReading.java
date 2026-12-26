package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Space;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.reading.Reading;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * The reading of the head of a DocBook document.
 *
 * <p>The byline of an author is the person name as written, with each line end between its parts
 * kept as a line end, followed by a space and the address where the author has one. The initials of
 * the author, the revision history, the organization and the front and back covers are passed over,
 * because nothing is written of them. Anything else in the head is something the writer does not know, and stops the
 * conversion.
 *
 * @param reading the reading of the document
 */
record HeadReading(Reading reading) {

    private static final Set<String> PASSED = Set.of("authorinitials", "revhistory", "orgname", "cover");

    private static final Set<String> READ = Set.of(
        "title", "subtitle", "author", "authorgroup", "date", "abstract", "copyright"
    );

    private static final String AUTHOR = "author";

    /**
     * Reads the head of a document.
     *
     * @param info the element holding the head
     * @return what the head says
     */
    Head head(Element info) {
        Nodes.elements(info).stream()
            .filter(element -> !READ.contains(element.getLocalName()) && !PASSED.contains(element.getLocalName()))
            .findFirst().ifPresent(HeadReading::refused);
        return new Head(
            this.line(info, "title"), this.line(info, "subtitle"), authors(info), this.line(info, "date"),
            Nodes.child(info, "abstract").map(this.reading()::blocks).orElseGet(List::of),
            Nodes.child(info, "copyright").map(copyright -> TextTokens.of(copyright.getTextContent()).trimmed())
                .orElseGet(Inlines::empty)
        );
    }

    private Inlines line(Element info, String name) {
        return Nodes.child(info, name).map(element -> this.reading().inlines(element).trimmed())
            .orElseGet(Inlines::empty);
    }

    private static List<Inlines> authors(Element info) {
        return Nodes.elements(info).stream().flatMap(HeadReading::authorsOf).map(HeadReading::byline).toList();
    }

    private static Stream<Element> authorsOf(Element element) {
        return switch (element.getLocalName()) {
            case AUTHOR -> Stream.of(element);
            case "authorgroup" -> Nodes.elements(element).stream().filter(inner -> AUTHOR.equals(inner.getLocalName()));
            case null, default -> Stream.empty();
        };
    }

    private static Inlines byline(Element author) {
        Inlines name = Nodes.child(author, "personname").map(HeadReading::name).orElseGet(Inlines::empty);
        return Nodes.child(author, "email")
            .map(email -> name.plus(new Inlines(List.of(new Space(), new Characters(email.getTextContent().strip())))))
            .orElse(name).trimmed();
    }

    private static Inlines name(Element person) {
        return Nodes.children(person).stream().map(HeadReading::part).reduce(Inlines.empty(), Inlines::plus).trimmed();
    }

    private static Inlines part(Node node) {
        return TextTokens.of(node.getTextContent());
    }

    private static void refused(Element element) {
        throw new FailedRunException(
            "The DOCX writer cannot convert the DocBook element <%s> in the head of the document"
                .formatted(element.getLocalName())
        );
    }
}

package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.SequencedMap;
import org.w3c.dom.Element;

/**
 * Every part of one converted document, written against a reference document.
 *
 * <p>The parts the writer writes come first, in a fixed order, and the parts carried over from the
 * reference document after them. The styles, the settings and the section properties are taken from
 * the reference document, and from the reference document adocent carries where it lacks them.
 *
 * @param reference the reference document of the conversion
 * @param bundled   the reference document adocent carries
 * @param language  the language the document is written in
 * @param contents  the table of contents of the document
 */
record WordParts(
    ReferencePackage reference, ReferencePackage bundled, DocumentLanguage language,
    TableOfContents contents
) {

    private static final String SETTINGS = "word/settings.xml";

    /**
     * Writes the parts of one document.
     *
     * @param document  the document
     * @param directory the directory the resources the document points at are resolved against
     * @return the bytes of every part, under its name, in the order the archive lists them
     */
    SequencedMap<String, byte[]> written(DocbookDocument document, Path directory) {
        CarriedParts carried = new CarriedParts(this.reference(), this.bundled());
        Writing writing = new Writing(carried.numbered() + RelationshipsPart.CARRIED, directory);
        String body = new DocumentPart(document, this.layout(), this.contents(), this.language()).markup(writing);
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        put(
            parts, "[Content_Types].xml",
            new ContentTypesPart(carried.headers(), carried.footers(), carried.media()).markup()
        );
        put(parts, "_rels/.rels", RelationshipsPart.packaged());
        put(parts, "word/document.xml", body);
        RelationshipsPart relationships = new RelationshipsPart(
            carried.numbered(), carried.relationships(), writing.hyperlinks()
        );
        put(parts, "word/_rels/document.xml.rels", relationships.document());
        put(parts, "word/_rels/footnotes.xml.rels", relationships.notes());
        put(parts, "word/numbering.xml", NumberingPart.markup(writing.lists()));
        put(parts, "word/styles.xml", new StylesPart(this.markup("word/styles.xml"), this.language().tag()).markup());
        put(parts, "word/footnotes.xml", NotePart.footnotes(writing.notes().markup()));
        put(parts, "word/comments.xml", NotePart.comments());
        this.described(parts, document.head());
        parts.putAll(carried.parts());
        return parts;
    }

    private void described(SequencedMap<String, byte[]> parts, Head head) {
        PropertiesPart properties = new PropertiesPart(head, this.language().tag(), this.contents().title());
        put(parts, "docProps/core.xml", properties.core());
        put(parts, "docProps/custom.xml", properties.custom());
        put(parts, SETTINGS, new SettingsPart(this.markup(SETTINGS), this.bundledMarkup(SETTINGS)).markup());
    }

    private Element layout() {
        return sections(this.markup("word/document.xml")).or(() -> sections(this.bundledMarkup("word/document.xml")))
            .orElseThrow(() -> new FailedRunException("Neither reference document sets the layout of its pages"));
    }

    private static Optional<Element> sections(Element document) {
        return Nodes.child(document, "body").flatMap(body -> Nodes.elements(body).stream().reduce((_, last) -> last))
            .filter(last -> "sectPr".equals(last.getLocalName()));
    }

    private Element markup(String name) {
        return this.reference().markup(name).orElseGet(() -> this.bundledMarkup(name));
    }

    private Element bundledMarkup(String name) {
        return this.bundled().markup(name).orElseThrow(
            () -> new FailedRunException("The reference document adocent carries lacks the part %s".formatted(name))
        );
    }

    private static void put(SequencedMap<String, byte[]> parts, String name, String markup) {
        parts.put(name, markup.getBytes(StandardCharsets.UTF_8));
    }
}

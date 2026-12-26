package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * The properties of a converted document: the core properties and the custom ones.
 *
 * <p>The title, the authors and the language are core properties, and the document is dated at the
 * fixed moment every part of the archive is dated at, so that converting a document twice writes the
 * same archive. The abstract, the copyright statement, the date, the subtitle and the title of the
 * table of contents are custom properties, written in the order of their names and only where the
 * document says them. Every property is written as plain text.
 *
 * @param head     what the head of the document says
 * @param language the tag of the language the document is written in
 * @param contents the title of the table of contents
 */
record PropertiesPart(Head head, String language, String contents) {

    /**
     * The moment every part of the archive is dated at.
     */
    static final String MOMENT = "1980-01-01T00:00:00Z";

    private static final int FIRST = 2;

    private static final String CORE_OPENING = "<cp:coreProperties"
        + " xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\""
        + " xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\""
        + " xmlns:dcmitype=\"http://purl.org/dc/dcmitype/\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">";

    private static final String CUSTOM_OPENING = "<Properties"
        + " xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/custom-properties\""
        + " xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\">";

    /**
     * Writes the core properties part.
     *
     * @return its markup
     */
    String core() {
        String creators = this.head().authors().stream().map(Inlines::text).collect(Collectors.joining("; "));
        return WordNamespaces.DECLARATION + CORE_OPENING
            + "<dc:title>%s</dc:title>".formatted(XmlText.escaped(this.head().title().text()))
            + "<dc:creator>%s</dc:creator>".formatted(XmlText.escaped(creators))
            + "<dc:language>%s</dc:language><cp:keywords></cp:keywords>".formatted(XmlText.escaped(this.language()))
            + "<dcterms:created xsi:type=\"dcterms:W3CDTF\">%s</dcterms:created>".formatted(MOMENT)
            + "<dcterms:modified xsi:type=\"dcterms:W3CDTF\">%s</dcterms:modified>".formatted(MOMENT)
            + "</cp:coreProperties>";
    }

    /**
     * Writes the custom properties part.
     *
     * @return its markup
     */
    String custom() {
        SortedMap<String, String> properties = new TreeMap<>();
        String summary = this.head().summary().stream().map(Block::text).collect(Collectors.joining());
        properties.put("abstract", summary);
        properties.put("copyright", this.head().copyright().text());
        properties.put("date", this.head().date().text());
        properties.put("subtitle", this.head().subtitle().text());
        properties.put("toc-title", this.contents());
        properties.values().removeIf(String::isEmpty);
        AtomicInteger number = new AtomicInteger(FIRST);
        return WordNamespaces.DECLARATION + CUSTOM_OPENING + properties.entrySet().stream()
            .map(property -> property(property, number.getAndIncrement())).collect(Collectors.joining())
            + "</Properties>";
    }

    private static String property(Map.Entry<String, String> property, int number) {
        return ("<property fmtid=\"{D5CDD505-2E9C-101B-9397-08002B2CF9AE}\" pid=\"%d\" name=\"%s\">"
            + "<vt:lpwstr>%s</vt:lpwstr></property>")
            .formatted(number, XmlText.escaped(property.getKey()), XmlText.escaped(property.getValue()));
    }
}

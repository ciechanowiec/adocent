package eu.ciechanowiec.adocent.rule.source;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;

/**
 * An editable document of headed sections, written by hand as a word-processed document or as an
 * open-format text.
 *
 * <p>Each paragraph is given with the kind of paragraph it is: {@code p} for body text, {@code h1} to
 * {@code h3} for a heading of that level, and, in a word-processed document only, {@code t} for a
 * title that is no heading, {@code d1} for a paragraph naming the first outline level itself,
 * {@code b} for a paragraph in the first heading style naming itself body text, {@code c1} for a
 * paragraph in a style of its own based on the first heading style, {@code l} for a paragraph in a
 * style based on itself, {@code q} for a paragraph in a style based on the first heading style that
 * names itself body text, {@code x} for body text that a tracked change records as a former
 * first-level heading, and {@code y} for a first-level heading that a tracked change records as
 * former body text. The second heading style names no outline level and is known by its built-in
 * name alone, as a program showing its styles in another language writes it. An open-format text
 * writes every kind of heading as a heading element and every other paragraph as a paragraph. A
 * paragraph may carry markup of its own, written as it stands.
 *
 * @param paragraphs the kind and the text of every paragraph, in order
 * @param footnote   the wording of the one footnote of a word-processed document, or empty for none
 */
public record HeadedDocument(List<Map.Entry<String, String>> paragraphs, String footnote) {

    private static final String HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

    private static final String WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";

    private static final String TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";

    private static final String CHANGE = "<w:pPrChange w:id=\"1\" w:author=\"A\" w:date=\"2026-01-01T00:00:00Z\">";

    private static final Map<String, String> WORD_KINDS = Map.ofEntries(
        Map.entry("p", ""), Map.entry("h1", style("Heading1")), Map.entry("h2", style("Nagwek2")),
        Map.entry("h3", style("Heading3")), Map.entry("t", style("Title")),
        Map.entry("d1", "<w:pPr><w:outlineLvl w:val=\"0\"/></w:pPr>"),
        Map.entry("b", "<w:pPr><w:pStyle w:val=\"Heading1\"/><w:outlineLvl w:val=\"9\"/></w:pPr>"),
        Map.entry("c1", style("Custom")), Map.entry("l", style("Loop")), Map.entry("q", style("Quiet")),
        Map.entry(
            "x", "<w:pPr>" + CHANGE + "<w:pPr><w:pStyle w:val=\"Heading1\"/><w:outlineLvl w:val=\"0\"/></w:pPr>"
                + "</w:pPrChange></w:pPr>"
        ),
        Map.entry(
            "y", "<w:pPr><w:pStyle w:val=\"Heading1\"/>" + CHANGE + "<w:pPr><w:pStyle w:val=\"Normal\"/></w:pPr>"
                + "</w:pPrChange></w:pPr>"
        )
    );

    private static final Map<String, String> OPEN_LEVELS = Map.of(
        "h1", "1", "d1", "1", "c1", "1", "h2", "2", "h3", "3", "y", "1"
    );

    private static final String STYLES = "<w:style w:type=\"paragraph\" w:styleId=\"Heading1\">"
        + "<w:name w:val=\"heading 1\"/><w:basedOn w:val=\"Normal\"/><w:pPr><w:outlineLvl w:val=\"0\"/></w:pPr>"
        + "</w:style><w:style w:type=\"paragraph\" w:styleId=\"Nagwek2\"><w:name w:val=\"heading 2\"/></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Heading3\"><w:name w:val=\"Heading 3\"/>"
        + "<w:pPr><w:outlineLvl w:val=\"2\"/></w:pPr></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Title\"><w:name w:val=\"Title\"/></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Custom\"><w:name w:val=\"Chapter\"/>"
        + "<w:basedOn w:val=\"Heading1\"/></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Quiet\"><w:basedOn w:val=\"Heading1\"/>"
        + "<w:pPr><w:outlineLvl w:val=\"9\"/></w:pPr></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Loop\"><w:basedOn w:val=\"Loop\"/></w:style>"
        + "<w:style w:type=\"paragraph\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>";

    /**
     * Copies the paragraphs so that the document stays the one it was described as.
     */
    public HeadedDocument {
        paragraphs = List.copyOf(paragraphs);
    }

    /**
     * Describes a document without a footnote.
     *
     * @param paragraphs the kind and the text of every paragraph, in order
     */
    public HeadedDocument(List<Map.Entry<String, String>> paragraphs) {
        this(paragraphs, "");
    }

    /**
     * Writes the document as a word-processed document with its heading styles.
     *
     * @return the bytes of the container
     */
    public byte[] word() {
        String body = this.paragraphs()
            .stream()
            .map(
                paragraph -> "<w:p>%s<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r></w:p>".formatted(
                    WORD_KINDS.get(paragraph.getKey()), paragraph.getValue()
                )
            )
            .collect(Collectors.joining());
        Map<String, String> parts = new TreeMap<>(
            Map.of(
                "word/document.xml", "%s<w:document xmlns:w=\"%s\"><w:body>%s</w:body></w:document>".formatted(
                    HEAD, WORD, body
                ),
                "word/styles.xml", "%s<w:styles xmlns:w=\"%s\">%s</w:styles>".formatted(HEAD, WORD, STYLES)
            )
        );
        if (!this.footnote().isEmpty()) {
            parts.put(
                "word/footnotes.xml",
                "%s<w:footnotes xmlns:w=\"%s\"><w:footnote><w:p><w:r><w:t>%s</w:t></w:r></w:p></w:footnote>"
                    .formatted(HEAD, WORD, this.footnote()) + "</w:footnotes>"
            );
        }
        return zipped(parts);
    }

    /**
     * Writes the document as an open-format text.
     *
     * @return the bytes of the container
     */
    public byte[] open() {
        String body = this.paragraphs()
            .stream()
            .map(paragraph -> opened(paragraph.getKey(), paragraph.getValue()))
            .collect(Collectors.joining());
        return zipped(
            Map.of(
                "content.xml",
                ("%s<office:document-content xmlns:office=\"%s\" xmlns:text=\"%s\"><office:body><office:text>%s"
                    + "</office:text></office:body></office:document-content>").formatted(HEAD, OFFICE, TEXT, body)
            )
        );
    }

    private static String opened(String kind, String text) {
        String level = OPEN_LEVELS.getOrDefault(kind, "");
        return level.isEmpty()
            ? "<text:p>%s</text:p>".formatted(text)
            : "<text:h text:outline-level=\"%s\">%s</text:h>".formatted(level, text);
    }

    private static String style(String identifier) {
        return "<w:pPr><w:pStyle w:val=\"%s\"/></w:pPr>".formatted(identifier);
    }

    @SneakyThrows
    private static byte[] zipped(Map<String, String> parts) {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (ZipOutputStream container = new ZipOutputStream(written)) {
            for (Map.Entry<String, String> part : new TreeMap<>(parts).entrySet()) {
                added(container, part);
            }
        }
        return written.toByteArray();
    }

    private static void added(ZipOutputStream container, Map.Entry<String, String> part) throws IOException {
        container.putNextEntry(new ZipEntry(part.getKey()));
        container.write(part.getValue().getBytes(StandardCharsets.UTF_8));
        container.closeEntry();
    }
}

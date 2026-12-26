package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.rule.source.pdf.PagedPdf;
import eu.ciechanowiec.adocent.rule.source.section.HeadedDocument;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Real act archives with the same structural content in each supported format.
 *
 * @param pages the lines of the act on each PDF page, paragraphs in the other formats
 */
public record ActArchive(List<List<String>> pages) {

    private static final String PDF = "pdf";

    /**
     * Keeps fixture input independent of subsequent list changes.
     */
    public ActArchive {
        pages = List.copyOf(pages.stream().map(List::copyOf).toList());
    }

    /**
     * Writes an archive whose raised numbers use native format features.
     *
     * @param suffix the archive suffix
     * @return the real archive bytes
     */
    public byte[] bytes(String suffix) {
        List<String> lines = this.pages().stream().flatMap(List::stream).toList();
        if (PDF.equals(suffix)) {
            return new PagedPdf(
                this.pages().stream().map(page -> page.stream().map(ActArchive::pdf).toList()).toList(), false
            ).bytes();
        }
        return "docx".equals(suffix) ? word(lines) : html(lines);
    }

    private static byte[] word(List<String> lines) {
        return new HeadedDocument(
            lines.stream().map(
                line -> Map.entry(
                    "p", escaped(line).replaceAll(
                        "\\^([^\\^]+)\\^",
                        "</w:t></w:r><w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr><w:t>$1"
                            + "</w:t></w:r><w:r><w:t>"
                    )
                )
            ).toList()
        ).word();
    }

    private static byte[] html(List<String> lines) {
        return lines.stream().map(
            line -> "<p>" + escaped(line).replaceAll("\\^([^\\^]+)\\^", "<sup>$1</sup>") + "</p>"
        ).collect(Collectors.joining()).getBytes(StandardCharsets.UTF_8);
    }

    private static String escaped(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String pdf(String line) {
        return line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").replace("§", "\\247")
            .replaceAll("\\^([^\\^]+)\\^", ") Tj /F1 7 Tf 4 Ts ($1) Tj 0 Ts /F1 12 Tf (");
    }
}

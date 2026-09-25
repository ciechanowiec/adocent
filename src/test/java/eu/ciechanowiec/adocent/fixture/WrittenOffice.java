package eu.ciechanowiec.adocent.fixture;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;

/**
 * One container of marked-up parts, written the way the format the fixtures exercise writes it.
 *
 * <p>A word-processed document, a slide deck, a spreadsheet and an open-format document are all
 * compressed folders, so one writer serves all four and each of them is a different set of parts.
 * Only the parts the quote check reads are written: nothing here is opened by the program that
 * would normally write the format, and a part no rule reads would be bytes carried for nothing.
 *
 * @param parts the parts of the container, keyed by the name each is stored under
 */
record WrittenOffice(Map<String, String> parts) {

    private static final String HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

    private static final String WORD_SPACE
        = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private static final String SLIDE_SPACE
        = "http://schemas.openxmlformats.org/presentationml/2006/main";

    private static final String DRAWING_SPACE
        = "http://schemas.openxmlformats.org/drawingml/2006/main";

    private static final String SHEET_SPACE
        = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    private static final String RELATION_SPACE
        = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    private static final String PACKAGE_SPACE = "http://schemas.openxmlformats.org/package/2006/relationships";

    private static final String OFFICE_SPACE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";

    private static final String TABLE_SPACE = "urn:oasis:names:tc:opendocument:xmlns:table:1.0";

    private static final String TEXT_SPACE = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";

    private static final String WORD_PREFIX = "w";

    /*
     * The wording a word-processed container carries in its footnotes.
     */
    private static final String FOOTNOTE = "The footnote records the storage policy review.";

    /*
     * The wording a word-processed container carries in its endnotes.
     */
    private static final String ENDNOTE = "The endnote names the registrar of the platform.";

    /*
     * The wording a slide deck carries in its presenter notes.
     */
    private static final String NOTE = "The presenter note repeats the retention of the records.";

    /*
     * The wording a workbook carries in a cell written inline rather than shared, and in the cell of
     * the fourth row of an open-format workbook.
     */
    private static final String CELL = "The inline cell states the review cadence.";

    /**
     * Copies the parts so that the container stays the container it was described as.
     */
    WrittenOffice {
        parts = Map.copyOf(parts);
    }

    @Override
    public Map<String, String> parts() {
        return Map.copyOf(this.parts);
    }

    /**
     * Writes a word-processed document carrying the wording, a footnote and an endnote.
     *
     * @return the bytes of the container
     */
    static byte[] word() {
        return new WrittenOffice(
            Map.of(
                "word/document.xml", bodied("document", ArchivedText.LINES),
                "word/footnotes.xml", bodied("footnotes", List.of(FOOTNOTE)),
                "word/endnotes.xml", bodied("endnotes", List.of(ENDNOTE))
            )
        ).bytes();
    }

    /**
     * Writes a slide deck carrying the wording on one slide and a presenter note under it.
     *
     * @return the bytes of the container
     */
    static byte[] slides() {
        return new WrittenOffice(
            Map.of(
                "ppt/slides/slide1.xml", slided("sld", ArchivedText.LINES),
                "ppt/notesSlides/notesSlide1.xml", slided("notes", List.of(NOTE))
            )
        ).bytes();
    }

    /**
     * Writes a workbook whose one worksheet, {@code Records}, carries the wording as shared strings in
     * the first column of rows 1 to 3, one string cell inline in row 4, and the number 90 in B1.
     *
     * @return the bytes of the container
     */
    static byte[] sheet() {
        String shared = ArchivedText.LINES.stream()
            .map("<si><t>%s</t></si>"::formatted)
            .collect(Collectors.joining());
        String rows = IntStream.range(0, ArchivedText.LINES.size())
            .mapToObj(
                index -> "<row r=\"%d\"><c r=\"A%d\" t=\"s\"><v>%d</v></c>%s</row>".formatted(
                    index + 1, index + 1, index, index == 0 ? "<c r=\"B1\"><v>90</v></c>" : ""
                )
            )
            .collect(Collectors.joining());
        return new WrittenOffice(
            Map.of(
                "xl/workbook.xml",
                ("%s<workbook xmlns=\"%s\" xmlns:r=\"%s\"><sheets><sheet name=\"Records\" sheetId=\"1\" "
                    + "r:id=\"rId1\"/></sheets></workbook>").formatted(HEAD, SHEET_SPACE, RELATION_SPACE),
                "xl/_rels/workbook.xml.rels",
                ("%s<Relationships xmlns=\"%s\"><Relationship Id=\"rId1\" Type=\"%s/worksheet\" "
                    + "Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"%s/sharedStrings\" "
                    + "Target=\"sharedStrings.xml\"/></Relationships>")
                    .formatted(HEAD, PACKAGE_SPACE, RELATION_SPACE, RELATION_SPACE),
                "xl/sharedStrings.xml",
                "%s<sst xmlns=\"%s\">%s</sst>".formatted(HEAD, SHEET_SPACE, shared),
                "xl/worksheets/sheet1.xml",
                ("%s<worksheet xmlns=\"%s\"><sheetData>%s<row r=\"4\"><c r=\"A4\" t=\"inlineStr\"><is><t>%s</t>"
                    + "</is></c></row></sheetData></worksheet>")
                    .formatted(HEAD, SHEET_SPACE, rows, CELL)
            )
        ).bytes();
    }

    /**
     * Writes an open-format workbook whose one sheet, {@code Records}, carries the wording in the first
     * column of rows 1 to 3, one more string cell in row 4, and the number 90 shown in B1.
     *
     * @return the bytes of the container
     */
    static byte[] spreadsheet() {
        String rows = IntStream.range(0, ArchivedText.LINES.size())
            .mapToObj(
                index -> "<table:table-row>%s%s</table:table-row>".formatted(
                    cell("string", ArchivedText.LINES.get(index)), index == 0 ? cell("float", "90") : ""
                )
            )
            .collect(Collectors.joining());
        return new WrittenOffice(
            Map.of(
                "content.xml",
                ("%s<office:document-content xmlns:office=\"%s\" xmlns:text=\"%s\" xmlns:table=\"%s\">"
                    + "<office:body><office:spreadsheet><table:table table:name=\"Records\">%s"
                    + "<table:table-row>%s</table:table-row></table:table></office:spreadsheet></office:body>"
                    + "</office:document-content>")
                    .formatted(HEAD, OFFICE_SPACE, TEXT_SPACE, TABLE_SPACE, rows, cell("string", CELL))
            )
        ).bytes();
    }

    private static String cell(String type, String text) {
        return "<table:table-cell office:value-type=\"%s\"><text:p>%s</text:p></table:table-cell>".formatted(
            type, text
        );
    }

    /**
     * Writes an open-format container carrying the wording in the one part such a container keeps.
     *
     * @return the bytes of the container
     */
    static byte[] open() {
        String written = ArchivedText.LINES.stream()
            .map("<text:p>%s</text:p>"::formatted)
            .collect(Collectors.joining());
        return new WrittenOffice(
            Map.of(
                "content.xml",
                ("%s<office:document-content xmlns:office=\"%s\" xmlns:text=\"%s\"><office:body>"
                    + "<office:text>%s</office:text></office:body></office:document-content>")
                    .formatted(HEAD, OFFICE_SPACE, TEXT_SPACE, written)
            )
        ).bytes();
    }

    @SneakyThrows
    private byte[] bytes() {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (ZipOutputStream container = new ZipOutputStream(written)) {
            for (Map.Entry<String, String> part : this.parts().entrySet()) {
                added(container, part);
            }
        }
        return written.toByteArray();
    }

    private static void added(
        ZipOutputStream container, Map.Entry<String, String> part
    ) throws IOException {
        container.putNextEntry(new ZipEntry(part.getKey()));
        container.write(part.getValue().getBytes(StandardCharsets.UTF_8));
        container.closeEntry();
    }

    private static String bodied(String root, Collection<String> lines) {
        return "%s<%s:%s xmlns:%s=\"%s\"><%s:body>%s</%s:body></%s:%s>".formatted(
            HEAD, WORD_PREFIX, root, WORD_PREFIX, WORD_SPACE, WORD_PREFIX,
            runs(WORD_PREFIX, lines), WORD_PREFIX, WORD_PREFIX, root
        );
    }

    private static String slided(String root, Collection<String> lines) {
        return ("%s<p:%s xmlns:p=\"%s\" xmlns:a=\"%s\"><p:cSld><p:spTree>%s</p:spTree></p:cSld>"
            + "</p:%s>").formatted(HEAD, root, SLIDE_SPACE, DRAWING_SPACE, runs("a", lines), root);
    }

    private static String runs(String prefix, Collection<String> lines) {
        return lines.stream()
            .map(
                line -> "<%s:p><%s:r><%s:t>%s</%s:t></%s:r></%s:p>"
                    .formatted(prefix, prefix, prefix, line, prefix, prefix, prefix)
            )
            .collect(Collectors.joining());
    }
}

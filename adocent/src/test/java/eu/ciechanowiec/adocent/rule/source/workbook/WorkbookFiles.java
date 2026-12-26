package eu.ciechanowiec.adocent.rule.source.workbook;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Minimal valid workbooks of both formats, written the way the programs that write them lay them out.
 *
 * <p>A workbook of the office format carries its content types, the relationship to its workbook
 * part, the workbook part listing the sheets, the relationships of that part, a table of shared
 * strings and one part per worksheet, and one chart sheet that the sheet list may name. A workbook of
 * the open format carries its media type first and uncompressed, a manifest, and a content part whose
 * styles hold the literal text of a number format ahead of the body.
 */
@UtilityClass
public final class WorkbookFiles {

    /**
     * The archive path the workbooks of the tests are kept under, without a suffix.
     */
    public static final String PATH = ".adocent/resources/sources/prices";

    private static final String HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";

    private static final String MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";

    private static final String RELATIONSHIPS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    private static final String PACKAGE = "http://schemas.openxmlformats.org/package/2006/relationships";

    private static final String MEDIA_TYPE = "mimetype";

    private static final String OPEN_TYPE = "application/vnd.oasis.opendocument.spreadsheet";

    private static final String RELATION = "<Relationship Id=\"%s\" Type=\"" + RELATIONSHIPS + "/%s\" Target=\"%s\"/>";

    /**
     * Writes a workbook of the office format.
     *
     * @param sheets     the sheet elements of the workbook part, the n-th worksheet under {@code rId<n>}
     *                   and the chart sheet under {@code rId90}
     * @param worksheets the sheet data of each worksheet part, in the order of their identifiers
     * @param shared     the items of the table of shared strings, each as its inner markup
     * @return the bytes of the workbook
     */
    public static byte[] office(String sheets, List<String> worksheets, List<String> shared) {
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put("[Content_Types].xml", types(worksheets.size()));
        parts.put(
            "_rels/.rels",
            HEAD + "<Relationships xmlns=\"" + PACKAGE + "\"><Relationship Id=\"rId1\" Type=\"" + RELATIONSHIPS
                + "/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
        );
        parts.put(
            "xl/workbook.xml",
            HEAD + "<workbook xmlns=\"" + MAIN + "\" xmlns:r=\"" + RELATIONSHIPS + "\"><sheets>" + sheets
                + "</sheets></workbook>"
        );
        parts.put("xl/_rels/workbook.xml.rels", relations(worksheets.size()));
        parts.put(
            "xl/sharedStrings.xml",
            HEAD + "<sst xmlns=\"" + MAIN + "\">"
                + shared.stream().map("<si>%s</si>"::formatted).collect(Collectors.joining()) + "</sst>"
        );
        IntStream.range(0, worksheets.size()).forEach(
            index -> parts.put(
                "xl/worksheets/sheet%d.xml".formatted(index + 1),
                HEAD + "<worksheet xmlns=\"" + MAIN + "\" xmlns:r=\"" + RELATIONSHIPS + "\"><sheetData>"
                    + worksheets.get(index) + "</sheetData></worksheet>"
            )
        );
        parts.put("xl/chartsheets/sheet1.xml", HEAD + "<chartsheet xmlns=\"" + MAIN + "\"/>");
        return zipped(parts);
    }

    /**
     * Writes a workbook of the open format.
     *
     * @param tables the tables of the spreadsheet body, each as its markup
     * @return the bytes of the workbook
     */
    public static byte[] open(String tables) {
        Map<String, String> parts = new LinkedHashMap<>();
        parts.put(MEDIA_TYPE, OPEN_TYPE);
        parts.put(
            "META-INF/manifest.xml",
            HEAD + "<manifest:manifest xmlns:manifest=\"urn:oasis:names:tc:opendocument:xmlns:manifest:1.0\" "
                + "manifest:version=\"1.3\"><manifest:file-entry manifest:full-path=\"/\" manifest:media-type=\""
                + OPEN_TYPE + "\"/><manifest:file-entry manifest:full-path=\"content.xml\" "
                + "manifest:media-type=\"text/xml\"/></manifest:manifest>"
        );
        parts.put(
            "content.xml",
            HEAD + "<office:document-content xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\" "
                + "xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\" "
                + "xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\" "
                + "xmlns:number=\"urn:oasis:names:tc:opendocument:xmlns:datastyle:1.0\" "
                + "xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" "
                + "xmlns:draw=\"urn:oasis:names:tc:opendocument:xmlns:drawing:1.0\" office:version=\"1.3\">"
                + "<office:automatic-styles><number:percentage-style style:name=\"N11\"><number:number/>"
                + "<number:text>% of stock</number:text></number:percentage-style></office:automatic-styles>"
                + "<office:body><office:spreadsheet>" + tables + "</office:spreadsheet></office:body>"
                + "</office:document-content>"
        );
        return zipped(parts);
    }

    /**
     * Writes a workbook under the archive path, with the suffix given.
     *
     * @param root   the directory the project lies in
     * @param suffix the suffix of the file, dot included
     * @param bytes  the workbook
     * @return the archive path the workbook was written under
     */
    @SneakyThrows
    public static String written(Path root, String suffix, byte[] bytes) {
        Path archive = root.resolve(PATH + suffix);
        Files.createDirectories(archive.getParent());
        Files.write(archive, bytes);
        return PATH + suffix;
    }

    private static String types(int worksheets) {
        return HEAD + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/xl/workbook.xml\" ContentType=\""
            + "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
            + IntStream.rangeClosed(1, worksheets)
                .mapToObj(
                    index -> "<Override PartName=\"/xl/worksheets/sheet%d.xml\" ContentType=\"".formatted(index)
                        + "application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                ).collect(Collectors.joining())
            + "<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\""
            + "application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/></Types>";
    }

    private static String relations(int worksheets) {
        return HEAD + "<Relationships xmlns=\"" + PACKAGE + "\">"
            + IntStream.rangeClosed(1, worksheets)
                .mapToObj(
                    index -> RELATION.formatted(
                        "rId%d".formatted(index), "worksheet", "worksheets/sheet%d.xml".formatted(index)
                    )
                ).collect(Collectors.joining())
            + RELATION.formatted("rId90", "chartsheet", "/xl/chartsheets/sheet1.xml")
            + RELATION.formatted("rId91", "sharedStrings", "sharedStrings.xml")
            + RELATION.formatted("rId92", "hyperlink\" TargetMode=\"External", "https://example.org/")
            + "</Relationships>";
    }

    /*
     * The media type of an open-format container is stored uncompressed, so a reader finds it at a
     * fixed offset without inflating anything.
     */
    private static ZipEntry entry(String name, byte[] bytes) {
        ZipEntry entry = new ZipEntry(name);
        if (MEDIA_TYPE.equals(name)) {
            CRC32 sum = new CRC32();
            sum.update(bytes);
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(bytes.length);
            entry.setCrc(sum.getValue());
        }
        return entry;
    }

    /**
     * Writes a container of the parts given, in their order.
     *
     * @param parts the parts, keyed by the name each is stored under
     * @return the bytes of the container
     */
    @SneakyThrows
    static byte[] zipped(Map<String, String> parts) {
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        try (ZipOutputStream container = new ZipOutputStream(written)) {
            for (Map.Entry<String, String> part : parts.entrySet()) {
                byte[] bytes = part.getValue().getBytes(StandardCharsets.UTF_8);
                container.putNextEntry(entry(part.getKey(), bytes));
                container.write(bytes);
                container.closeEntry();
            }
        }
        return written.toByteArray();
    }
}

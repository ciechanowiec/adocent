package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A reference document of a project supplies the styles, settings and carried parts of a document,
 * and the reference document adocent carries supplies whatever it leaves out.
 */
class ReferenceTest {

    private static final String SETTINGS = "word/settings.xml";

    private static final String RELATIONSHIPS = "word/_rels/document.xml.rels";

    private static final String HEADER = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/header";

    private static final int[] LOCAL = {0x04034B50, 30};

    private static final int[] DESCRIPTOR = {0x08074B50, 16};

    private static final int[] CENTRAL = {0x02014B50, 46};

    private static final int[] END = {0x06054B50, 22};

    private static final short VERSION = 20;

    private static final short DESCRIBED = 8;

    private static final String MAIN = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"";

    @Test
    void keepsTheSettingsOfTheReferenceAndAddsTheOnesEveryDocumentCarries(@TempDir Path root) {
        Map<String, String> changed = Map.of(
            SETTINGS, "<?xml version=\"1.0\"?><w:settings " + MAIN + " xmlns:m=\"urn:m\"><w:mirrorMargins/>"
                + "<w:defaultTabStop w:val=\"500\"/><w:footnotePr/><m:mathPr/><w:themeFontLang w:val=\"de-DE\"/>"
                + "<w:compat/></w:settings>"
        );
        String settings = written(root, changed).text(SETTINGS);
        assertTrue(
            settings.contains(
                "<w:zoom w:percent=\"100\" /><w:embedSystemFonts /><w:mirrorMargins />"
                    + "<w:proofState w:grammar=\"clean\" w:spelling=\"clean\" />"
            ),
            settings
        );
        assertTrue(settings.contains("<w:defaultTabStop w:val=\"500\" />"), settings);
        assertTrue(
            settings.contains("<w:compat /><w:rsids>\n  </w:rsids><w:themeFontLang w:val=\"de-DE\" />"), settings
        );
        assertFalse(settings.contains("footnotePr") || settings.contains("mathPr"), settings);
    }

    @Test
    void keepsTheCodeStylesTheReferenceDefinesAndSetsNoLanguageItLacks(@TempDir Path root) {
        Map<String, String> changed = Map.of(
            "word/styles.xml", "<w:styles " + MAIN + "><w:style w:styleId=\"KeywordTok\"/></w:styles>"
        );
        String styles = written(root, changed).text("word/styles.xml");
        assertTrue(
            styles.startsWith(
                WordNamespaces.DECLARATION + "<w:styles " + MAIN + "><w:style w:styleId=\"KeywordTok\" />"
                    + "<w:style w:type=\"paragraph\" w:customStyle=\"1\" w:styleId=\"SourceCode\">"
            ), styles
        );
        assertEquals(1, styles.split("KeywordTok\"", -1).length - 1, styles);
        assertFalse(styles.contains("w:lang"), styles);
    }

    @Test
    void carriesTheHeadersFootersAndMediaOfTheReferenceAboveItsHighestRelationship(@TempDir Path root) {
        WrittenDocx written = written(root, headersFootersAndMedia());
        assertTrue(written.text(RELATIONSHIPS).contains("Id=\"rId85\" Target=\"numbering.xml\""));
        assertTrue(
            written.text(RELATIONSHIPS).contains(
                "<Relationship Id=\"rId77\" Target=\"header1.xml\" Type=\"http://schemas.openxmlformats.org/"
                    + "officeDocument/2006/relationships/header\" /><Relationship Id=\"rId12\""
            )
        );
        assertEquals(
            List.of(
                "word/header1.xml", "word/footer1.xml", "word/_rels/header1.xml.rels", "word/media/logo.png"
            ),
            written.names().subList(written.names().size() - 4, written.names().size())
        );
        assertTrue(
            written.text("[Content_Types].xml").endsWith(
                "header+xml\" /><Override PartName=\"/word/footer1.xml\" ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.wordprocessingml.footer+xml\" /><Override PartName=\"/word/media/logo.png\""
                    + " ContentType=\"image/png\" /></Types>"
            )
        );
    }

    @Test
    void takesWhatTheReferenceLacksFromTheReferenceAdocentCarries(@TempDir Path root) {
        Map<String, String> removed = new LinkedHashMap<>();
        removed.put("word/fontTable.xml", "");
        removed.put("word/_rels/fontTable.xml.rels", "");
        removed.put("docProps/app.xml", "");
        removed.put(SETTINGS, "");
        WrittenDocx written = written(root, removed);
        assertTrue(written.names().contains("word/fonts/font9001.odttf"));
        assertEquals(
            new String(bundledParts().get("docProps/app.xml"), StandardCharsets.UTF_8), written.text("docProps/app.xml")
        );
        assertTrue(written.text(SETTINGS).contains("<w:embedTrueTypeFonts />"));
    }

    @Test
    @SneakyThrows
    void refusesAReferenceThatIsNoArchive(@TempDir Path root) {
        Path reference = Files.writeString(root.resolve("reference.docx"), "plain");
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.of(root, WrittenDocx.OPENING + WrittenDocx.CLOSING, "en-US", reference)
        );
        assertEquals("The reference document %s is not a DOCX archive".formatted(reference), refusal.getMessage());
    }

    @Test
    void refusesAReferenceRelatingToAHeaderItLacks(@TempDir Path root) {
        String relationships = "<Relationships xmlns=\"" + WordNamespaces.RELATIONSHIPS + "\"><Relationship Id=\"rId1\""
            + " Type=\"" + HEADER + "\" Target=\"header9.xml\"/>"
            + "</Relationships>";
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> written(root, Map.of(RELATIONSHIPS, relationships))
        );
        assertEquals("The reference document relates to the part word/header9.xml it lacks", refusal.getMessage());
    }

    @Test
    void typesTheMediaOfTheReferenceByTheExtensionsOfTheirNamesWhateverTheirCase(@TempDir Path root) {
        Map<String, String> types = Map.of(
            "a.emf", "image/x-emf", "b.WMF", "image/x-wmf", "c.tif", "image/tiff", "d.tiff", "image/tiff",
            "e.bmp", "image/bmp", "f.wdp", "image/vnd.ms-photo", "g.JPEG", "image/jpeg", "h.svg", "image/svg+xml"
        );
        Map<String, String> media = new LinkedHashMap<>();
        types.keySet().forEach(name -> media.put("word/media/" + name, "x"));
        String typed = written(root, media).text("[Content_Types].xml");
        types.forEach(
            (name, type) -> assertTrue(
                typed.contains("<Override PartName=\"/word/media/%s\" ContentType=\"%s\" />".formatted(name, type)),
                typed
            )
        );
    }

    @Test
    void refusesAMediumOfNoKnownType(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> written(root, Map.of("word/media/odd.zzz", "?"))
        );
        assertEquals(
            "The reference document carries the medium word/media/odd.zzz of no known type", refusal.getMessage()
        );
    }

    @Test
    void refusesAReferenceThatCannotBeRead(@TempDir Path root) {
        Path reference = root.resolve("missing.docx");
        FailedRunException refusal = assertThrows(
            FailedRunException.class,
            () -> WrittenDocx.of(root, WrittenDocx.OPENING + WrittenDocx.CLOSING, "en-US", reference)
        );
        assertEquals(
            "The reference document %s cannot be read: NoSuchFileException".formatted(reference), refusal.getMessage()
        );
    }

    @Test
    @SneakyThrows
    void readsAReferenceWhosePartsAreStoredWithTheirSizesToldAfterThem(@TempDir Path root) {
        Path reference = Files.write(root.resolve("described.docx"), described(bundledParts()));
        WrittenDocx written = WrittenDocx.of(root, WrittenDocx.OPENING + WrittenDocx.CLOSING, "en-US", reference);
        assertEquals(
            WrittenDocx.article(root, "").text("word/styles.xml"), written.text("word/styles.xml")
        );
    }

    /*
     * Writes an empty article against the reference adocent carries with some parts changed, an empty
     * part standing for a part taken out.
     */
    @SneakyThrows
    private static WrittenDocx written(Path root, Map<String, String> changed) {
        Path reference = root.resolve("variant.docx");
        try (
            OutputStream file = Files.newOutputStream(reference);
            ZipOutputStream variant = new ZipOutputStream(file)
        ) {
            bundledParts().entrySet().stream().filter(part -> !changed.containsKey(part.getKey()))
                .forEach(part -> put(variant, part.getKey(), part.getValue()));
            changed.entrySet().stream().filter(part -> !part.getValue().isEmpty())
                .forEach(part -> put(variant, part.getKey(), part.getValue().getBytes(StandardCharsets.UTF_8)));
        }
        return WrittenDocx.of(root, WrittenDocx.OPENING + WrittenDocx.CLOSING, "en-US", reference);
    }

    @SneakyThrows
    private static void put(ZipOutputStream archive, String name, byte[] bytes) {
        archive.putNextEntry(new ZipEntry(name));
        archive.write(bytes);
        archive.closeEntry();
    }

    /*
     * An archive storing every part uncompressed, with its checksum and sizes told in a descriptor after
     * its data rather than in the header before it, as some writers of archives store them. Only the
     * directory at the end of the archive tells them ahead of the data.
     */
    private static byte[] described(Map<String, byte[]> parts) {
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        ByteArrayOutputStream directory = new ByteArrayOutputStream();
        CRC32 checksum = new CRC32();
        for (Map.Entry<String, byte[]> part : parts.entrySet()) {
            byte[] named = part.getKey().getBytes(StandardCharsets.UTF_8);
            byte[] data = part.getValue();
            checksum.reset();
            checksum.update(data);
            directory.writeBytes(
                little(CENTRAL).putShort(VERSION).putShort(VERSION).putShort(DESCRIBED)
                    .putShort((short) 0).putInt(0).putInt((int) checksum.getValue()).putInt(data.length)
                    .putInt(data.length).putShort((short) named.length).putInt(0).putInt(0).putInt(0)
                    .putInt(archive.size()).array()
            );
            directory.writeBytes(named);
            archive.writeBytes(
                little(LOCAL).putShort(VERSION).putShort(DESCRIBED).putShort((short) 0).putInt(0)
                    .putInt(0).putInt(0).putInt(0).putShort((short) named.length).putShort((short) 0).array()
            );
            archive.writeBytes(named);
            archive.writeBytes(data);
            archive.writeBytes(
                little(DESCRIPTOR).putInt((int) checksum.getValue()).putInt(data.length).putInt(data.length).array()
            );
        }
        int start = archive.size();
        archive.writeBytes(directory.toByteArray());
        archive.writeBytes(
            little(END).putInt(0).putShort((short) parts.size()).putShort((short) parts.size())
                .putInt(directory.size()).putInt(start).putShort((short) 0).array()
        );
        return archive.toByteArray();
    }

    private static ByteBuffer little(int... kind) {
        return ByteBuffer.allocate(kind[1]).order(ByteOrder.LITTLE_ENDIAN).putInt(kind[0]);
    }

    @SneakyThrows
    private static Map<String, byte[]> bundledParts() {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        try (
            ZipInputStream archive = new ZipInputStream(
                new ByteArrayInputStream(new CarriedResource("/embedded/conversion/reference.docx").bytes())
            )
        ) {
            Optional<ZipEntry> entry = Optional.ofNullable(archive.getNextEntry());
            while (entry.isPresent()) {
                parts.put(entry.get().getName(), archive.readAllBytes());
                entry = Optional.ofNullable(archive.getNextEntry());
            }
        }
        return parts;
    }

    /*
     * The parts of a reference document that relates a header and a footer under numbers of its own,
     * and carries a picture.
     */
    private static Map<String, String> headersFootersAndMedia() {
        Map<String, String> changed = new LinkedHashMap<>();
        String relationships = "<Relationships xmlns=\"" + WordNamespaces.RELATIONSHIPS
            + "\"><Relationship Id=\"rId77\""
            + " Type=\"" + HEADER + "\" Target=\"header1.xml\"/>"
            + "<Relationship Target=\"footer1.xml\" Id=\"rId12\""
            + " Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer\"/></Relationships>";
        changed.put(RELATIONSHIPS, relationships);
        changed.put("word/header1.xml", "<w:hdr " + MAIN + "/>");
        changed.put("word/_rels/header1.xml.rels", "<Relationships/>");
        changed.put("word/media/logo.png", "png");
        return changed;
    }
}

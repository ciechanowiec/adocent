package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A converted document is packaged with the parts, relationships and types the corrections expect.
 */
class PackageTest {

    private static final int CARRIED_FIRST = 18;

    private static final String LINKS = "<simpara><link xl:href=\"http://z.z\">z</link><footnote><simpara>"
        + "<link xl:href=\"http://a.a\">a</link></simpara></footnote> <link xl:href=\"http://z.z\">again</link>"
        + "</simpara>";

    @Test
    void listsTheWrittenPartsFirstAndTheCarriedPartsAfterThem(@TempDir Path root) {
        List<String> names = WrittenDocx.article(root, "").names();
        assertEquals(
            List.of(
                "[Content_Types].xml", "_rels/.rels", "word/document.xml", "word/_rels/document.xml.rels",
                "word/_rels/footnotes.xml.rels", "word/numbering.xml", "word/styles.xml", "word/footnotes.xml",
                "word/comments.xml", "docProps/core.xml", "docProps/custom.xml", "word/settings.xml",
                "docProps/app.xml", "word/theme/theme1.xml", "word/fontTable.xml", "word/webSettings.xml",
                "word/_rels/fontTable.xml.rels", "word/fonts/font9001.odttf"
            ),
            names.subList(0, CARRIED_FIRST)
        );
        assertEquals("word/footer1.xml", names.getLast());
    }

    @Test
    void relatesEveryAddressOnceToTheDocumentAndItsNotesOrderedByAddress(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(root, LINKS);
        String links = "<Relationship Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/"
            + "hyperlink\" Id=\"rId51\" Target=\"http://a.a\" TargetMode=\"External\" /><Relationship Type=\"http://"
            + "schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\" Id=\"rId49\" Target=\"http://"
            + "z.z\" TargetMode=\"External\" /></Relationships>";
        assertTrue(written.text("word/_rels/document.xml.rels").endsWith(links));
        assertTrue(
            written.text("word/_rels/document.xml.rels").contains(
                "<Relationship Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering\""
                    + " Id=\"rId48\" Target=\"numbering.xml\" />"
            )
        );
        assertEquals(
            WordNamespaces.DECLARATION + "<Relationships xmlns=\"" + WordNamespaces.RELATIONSHIPS + "\">" + links,
            written.text("word/_rels/footnotes.xml.rels")
        );
    }

    @Test
    void closesTheRelationshipsOfNotesEmptyWhenNothingIsLinked(@TempDir Path root) {
        assertEquals(
            WordNamespaces.DECLARATION + "<Relationships xmlns=\"" + WordNamespaces.RELATIONSHIPS + "\" />",
            WrittenDocx.article(root, "").text("word/_rels/footnotes.xml.rels")
        );
    }

    @Test
    void writesNotesWithTheirNumberOpeningTheirFirstParagraph(@TempDir Path root) {
        String notes = WrittenDocx.article(
            root, "<simpara>a<footnote><simpara>One</simpara><simpara>Two</simpara></footnote>"
                + "<footnote><formalpara><title>T</title></formalpara></footnote><footnote/></simpara>"
        ).text("word/footnotes.xml");
        String mark = """
            <w:r>
              <w:rPr>
                <w:rStyle w:val="FootnoteReference" />
              </w:rPr>
              <w:footnoteRef />
            </w:r>\
            """;
        String style = "<w:p><w:pPr><w:pStyle w:val=\"FootnoteText\" /></w:pPr>";
        assertTrue(
            notes.endsWith(
                "<w:footnote w:id=\"49\">" + style + mark + "<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>"
                    + "<w:r><w:t xml:space=\"preserve\">One</w:t></w:r></w:p>" + style
                    + "<w:r><w:t xml:space=\"preserve\">Two</w:t></w:r></w:p></w:footnote><w:footnote w:id=\"50\">"
                    + style + mark + "</w:p>" + style + "<w:r><w:t xml:space=\"preserve\">T</w:t></w:r></w:p>"
                    + "</w:footnote><w:footnote w:id=\"51\">" + style + mark + "</w:p></w:footnote></w:footnotes>"
            ),
            notes
        );
        assertTrue(notes.contains("<w:footnote w:type=\"separator\" w:id=\"-1\">"), notes);
    }

    @Test
    void typesEveryPartItCarries(@TempDir Path root) {
        String types = WrittenDocx.article(root, "").text("[Content_Types].xml");
        assertTrue(
            types.startsWith(
                WordNamespaces.DECLARATION + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-"
                    + "types\"><Default Extension=\"xml\" ContentType=\"application/xml\" /><Default Extension=\"rels\""
                    + " ContentType=\"application/vnd.openxmlformats-package.relationships+xml\" />"
            ),
            types
        );
        assertTrue(
            types.endsWith(
                "<Override PartName=\"/word/footer1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument."
                    + "wordprocessingml.footer+xml\" /></Types>"
            ),
            types
        );
    }

    @Test
    void numbersOneListWithoutMarker(@TempDir Path root) {
        String numbering = WrittenDocx.article(root, "").text("word/numbering.xml");
        assertTrue(numbering.contains("<w:abstractNum w:abstractNumId=\"990\"><w:nsid w:val=\"0000A990\" />"));
        assertTrue(
            numbering.contains(
                "<w:lvl w:ilvl=\"8\"><w:numFmt w:val=\"bullet\" /><w:lvlText w:val=\" \" />"
                    + "<w:lvlJc w:val=\"left\" /><w:pPr><w:ind w:left=\"6480\" w:hanging=\"360\" /></w:pPr></w:lvl>"
            )
        );
        assertTrue(
            numbering.endsWith("<w:num w:numId=\"1000\"><w:abstractNumId w:val=\"990\" /></w:num></w:numbering>")
        );
    }

    @Test
    void setsTheStylesInTheLanguageOfTheDocumentAndAddsTheCodeStyles(@TempDir Path root) {
        String docbook = WrittenDocx.OPENING + WrittenDocx.CLOSING;
        String styles = WrittenDocx.of(root, docbook, "pl-PL").text("word/styles.xml");
        assertTrue(styles.contains("<w:lang w:bidi=\"ar-SA\" w:eastAsia=\"en-US\" w:val=\"pl-PL\" />"), styles);
        assertTrue(styles.contains("<w:style w:default=\"1\" w:styleId=\"Normal\" w:type=\"paragraph\">"), styles);
        assertTrue(
            styles.endsWith(
                "<w:style w:type=\"character\" w:customStyle=\"1\" w:styleId=\"NormalTok\">"
                    + "<w:name w:val=\"NormalTok\" /><w:basedOn w:val=\"VerbatimChar\" /><w:rPr /></w:style></w:styles>"
            ),
            styles
        );
    }

    @Test
    void writesTheSettingsOfTheReferenceInTheOrderTheFormatPrescribes(@TempDir Path root) {
        String settings = WrittenDocx.article(root, "").text("word/settings.xml");
        assertTrue(
            settings.contains(
                "<w:zoom w:percent=\"100\" /><w:embedTrueTypeFonts /><w:embedSystemFonts />"
                    + "<w:saveSubsetFonts w:val=\"false\" /><w:proofState w:grammar=\"clean\" w:spelling=\"clean\" />"
            ),
            settings
        );
        assertFalse(settings.contains("footnotePr") || settings.contains("mathPr"), settings);
    }

    @Test
    void writesTheSamePartsWhenWritingTheSameDocumentTwice(@TempDir Path root) {
        WrittenDocx first = WrittenDocx.article(root, LINKS);
        byte[] firstBytes = bytes(root.resolve("written.docx"));
        WrittenDocx second = WrittenDocx.article(root, LINKS);
        assertEquals(first.names(), second.names());
        assertArrayEquals(firstBytes, bytes(root.resolve("written.docx")));
    }

    @Test
    @SneakyThrows
    void leavesTheTargetAndNoStagedArchiveBehindWhenTheWritingFails(@TempDir Path root) {
        Path target = Files.writeString(root.resolve("written.docx"), "kept");
        assertThrows(FailedRunException.class, () -> WrittenDocx.article(root, "<unknown/>"));
        assertEquals("kept", Files.readString(target));
        try (Stream<Path> files = Files.list(root)) {
            assertEquals(
                List.of("reference.docx", "written.docx"), files.map(Path::getFileName).map(Path::toString).sorted()
                    .toList()
            );
        }
    }

    @SneakyThrows
    private static byte[] bytes(Path file) {
        return Files.readAllBytes(file);
    }
}

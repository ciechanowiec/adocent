package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.note.WordNotes;
import eu.ciechanowiec.adocent.convert.docx.wordml.ArchiveParts;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What the formatting of a DOCX makes of the archive the DOCX writer wrote.
 *
 * <p>The archive the writer writes from the fixture document and the archive kept beside this test
 * settle what the formatting owes: the second is the formatted document the first is due to become.
 * Formatting the first has to give the second, part for part and byte for byte.
 *
 * <p>The fixture document is written so the rendering carries something for every correction the
 * formatting makes: a byline with an address, a heading with no text, lists nested three deep, a
 * table of its own and a table inside a list item, a picture inside a list item and a picture beside
 * one, a source block, a record list, a citation reused from an earlier one, and a cross-reference
 * that keeps one bookmark alive.
 */
class DocxFormattingTest {

    private static final String FORMATTED = "formatted.docx";

    private static final String DOCUMENT = "word/document.xml";

    private static final String FONTS = "word/fonts/";

    private static final String REFERENCE = "/embedded/conversion/reference.docx";

    @Test
    void formatsTheRenderingIntoTheExpectedArchive(@TempDir Path root) {
        Path formatted = ConversionFixture.skeleton(root);
        ArchiveParts expected = new ArchiveParts(ConvertWorkspace.at(root).carried(FORMATTED).value());
        new DocxFormatting(formatted).applied();
        assertEquals(List.of(), expected.differingFrom(new ArchiveParts(formatted)));
    }

    @Test
    void carriesEveryPartTheExpectedArchiveCarries(@TempDir Path root) {
        Path formatted = ConversionFixture.skeleton(root);
        ArchiveParts expected = new ArchiveParts(ConvertWorkspace.at(root).carried(FORMATTED).value());
        new DocxFormatting(formatted).applied();
        // The expected archive leaves out the embedded fonts, which the next test holds to the reference.
        assertEquals(expected.all().keySet(), withoutFonts(new ArchiveParts(formatted).all()).keySet());
    }

    @Test
    @SneakyThrows
    void embedsTheFontsOfTheCarriedReferenceDocumentUnchanged(@TempDir Path root) {
        Path formatted = ConversionFixture.skeleton(root);
        new DocxFormatting(formatted).applied();
        Path reference = Files.write(root.resolve("carried-reference.docx"), new CarriedResource(REFERENCE).bytes());
        Map<String, byte[]> carried = fonts(new ArchiveParts(reference).all());
        Map<String, byte[]> embedded = fonts(new ArchiveParts(formatted).all());
        assertFalse(carried.isEmpty());
        assertEquals(carried.keySet(), embedded.keySet());
        carried.forEach((name, bytes) -> assertArrayEquals(bytes, embedded.get(name), name));
    }

    private static Map<String, byte[]> withoutFonts(Map<String, byte[]> parts) {
        return parts.entrySet()
            .stream()
            .filter(part -> !part.getKey().startsWith(FONTS))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private static Map<String, byte[]> fonts(Map<String, byte[]> parts) {
        return parts.entrySet()
            .stream()
            .filter(part -> part.getKey().startsWith(FONTS))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Test
    void fitsWriterBlocksOnThePageAndInACellWithOnlyGridWidths(@TempDir Path root) {
        ConversionFixture fixture = new ConversionFixture(root, "wide-blocks");
        Path target = fixture.archive();
        String original = DocxArchive.read(target).text(DOCUMENT);
        fixture.intermediate().formatting(target).applied();
        String written = DocxArchive.read(target).text(DOCUMENT);
        assertEquals(text(ConversionFixture.body(original)), text(ConversionFixture.body(written)));
        // A box closes with a line of its own, which says nothing, so the blocks are read for what
        // they say rather than for how many paragraphs they are written as.
        assertEquals(spoken(ConversionFixture.body(original)), spoken(ConversionFixture.body(written)));
        String diagram = containing(written, "p", "instruction followed");
        String cell = containing(written, "p", "A diagram inside a table cell");
        String narrow = containing(written, "p", "| short |");
        // Every block stands in a box of its own, so each is fitted to the cell of its box rather than
        // to the column it was written in, at the advance of the code font of the carried reference.
        assertTrue(diagram.contains("<w:sz w:val=\"17\" />"), diagram);
        assertTrue(cell.contains("<w:sz w:val=\"15\" />"), cell);
        assertFalse(narrow.contains("<w:sz"), narrow);
    }

    @Test
    void formatsWriterSourceRowsAtSmallerSizeWithMonospacedLiterals(@TempDir Path root) {
        ConvertWorkspace.at(root).sourceRecord();
        Path formatted = new ConversionFixture(root, "source-record").archive();
        new DocxFormatting(formatted).applied();
        Map<String, byte[]> parts = new ArchiveParts(formatted).all();
        String document = xml(parts, "document");
        String metadata = containing(document, "tbl", "Gate Record Details");
        List<String> rows = elements(metadata, "tr");
        assertEquals(6, rows.size());
        assertEquals(
            List.of("Title", "Type", "Description", "Status", "Archived as", "SHA-256"),
            rows.stream().map(row -> text(elements(row, "tc").getFirst())).toList()
        );
        assertEquals(
            List.of(
                "Gate Record Details", "Other", "Paper index of records", "unknown",
                ".adocent/resources/sources/record.txt",
                "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87"
            ), rows.stream().map(row -> text(elements(row, "tc").getLast())).toList()
        );
        assertTrue(rows.stream().allMatch(row -> elements(row, "tc").size() == 2), metadata);
        assertTrue(elements(metadata, "r").stream().allMatch(run -> run.contains("<w:sz w:val=\"15\" />")), metadata);
        assertLiteral(metadata, ".adocent/resources/sources/record.txt");
        assertLiteral(metadata, "d60bbe80dfe546f858196df9fd6c6afad3871be37139d61c1c1e67cf2b9c7e87");
        String styles = xml(parts, "styles");
        String verbatim = containing(styles, "style", "w:styleId=\"VerbatimChar\"");
        assertTrue(
            verbatim.contains("<w:rFonts w:ascii=\"Source Code Pro\" w:hAnsi=\"Source Code Pro\" />"), verbatim
        );
        assertBodySize(document, styles);
        String ordinary = containing(document, "tbl", "Plain definition");
        assertEquals(2, elements(ordinary, "tc").size());
        assertTrue(elements(ordinary, "r").stream().allMatch(run -> run.contains("<w:sz w:val=\"15\" />")), ordinary);
        String displayed = containing(document, "p", "Displayed:: `example.txt`");
        assertTrue(displayed.contains("w:val=\"SourceCode\""), displayed);
        assertFalse(displayed.contains("<w:sz w:val=\"15\" />"), displayed);
        // The record, the ordinary table, and the box the displayed block of code stands in.
        assertEquals(3, elements(document, "tbl").size());
    }

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void retainsSuperscriptsAndLiteralQuotationContentWhenFinishingNotes(
        FootnotePlacement placement, @TempDir Path root
    ) {
        Path target = ConversionFixture.skeleton(root);
        DocxArchive original = DocxArchive.read(target);
        String quote = """
            <w:p><w:r><w:t xml:space="preserve">Legal note art. 21</w:t></w:r>
            <w:r><w:rPr><w:vertAlign w:val="superscript" /></w:rPr><w:t>2</w:t></w:r>
            <w:r><w:t xml:space="preserve">; art. 212; _literal_ `code` &amp; x^2^.</w:t></w:r></w:p>
            """;
        String note = "<w:footnote w:id=\"300\">" + quote + "</w:footnote>";
        original.with(
            "word/footnotes.xml", original.text("word/footnotes.xml").replace("</w:footnotes>", note + "</w:footnotes>")
        ).writtenTo(target);
        new DocxFormatting(target).applied();
        new WordNotes(placement).applied(target);
        String kind = placement == FootnotePlacement.FLOATING ? "footnote" : "endnote";
        String finished = containing(DocxArchive.read(target).text("word/" + kind + "s.xml"), kind, "Legal note");
        assertTrue(text(finished).endsWith(text(quote)), finished);
        assertEquals(
            List.of("2"), elements(finished, "r").stream()
                .filter(run -> run.contains("w:val=\"superscript\""))
                .map(DocxFormattingTest::text).toList()
        );
        assertFalse(containing(finished, "r", "212").contains("superscript"), finished);
    }

    private static void assertBodySize(String document, String styles) {
        String body = containing(document, "p", "The adjacent body describes the gate.");
        assertTrue(body.contains("w:val=\"FirstParagraph\""), body);
        assertFalse(body.contains("<w:sz"), body);
        String first = containing(styles, "style", "w:styleId=\"FirstParagraph\"");
        String inherited = containing(styles, "style", "w:styleId=\"BodyText\"");
        assertTrue(first.contains("<w:basedOn w:val=\"BodyText\" />"), first);
        assertTrue(inherited.contains("<w:basedOn w:val=\"Normal\" />"), inherited);
        assertFalse(first.contains("<w:sz"), first);
        assertFalse(inherited.contains("<w:sz"), inherited);
        assertFalse(containing(styles, "style", "w:styleId=\"Normal\"").contains("<w:sz"), styles);
        assertTrue(containing(styles, "docDefaults", "w:sz").contains("<w:sz w:val=\"22\" />"), styles);
    }

    private static void assertLiteral(String metadata, String literal) {
        String run = containing(metadata, "r", literal);
        assertEquals(literal, text(run));
        assertTrue(run.contains("<w:rStyle w:val=\"VerbatimChar\" />"), run);
        assertFalse(run.contains("<w:rFonts"), run);
    }

    private static String xml(Map<String, byte[]> parts, String name) {
        return new String(parts.get("word/" + name + ".xml"), StandardCharsets.UTF_8);
    }

    private static String containing(String xml, String name, String text) {
        return elements(xml, name).stream().filter(element -> element.contains(text)).findFirst().orElseThrow();
    }

    private static List<String> elements(String xml, String name) {
        return Pattern.compile("<w:" + name + "(?:\\s[^>]*)?>.*?</w:" + name + ">", Pattern.DOTALL)
            .matcher(xml).results().map(MatchResult::group).toList();
    }

    private static List<String> spoken(String xml) {
        return CodeBlockArea.in(xml).stream()
            .map(CodeBlockArea::text)
            .filter(value -> !value.isEmpty())
            .toList();
    }

    private static String text(String xml) {
        return elements(xml, "t").stream().map(element -> element.replaceAll("<[^>]+>", ""))
            .reduce("", String::concat);
    }
}

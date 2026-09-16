package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Korean labels retain their ordinal, source content, and list structure after export.
 */
class FixedKoreanLabelsTest {

    private static final String FIRST_LIST = "10";

    private static final int LAST_SINGLE = 14;

    private static final int FIRST_DOUBLE = 15;

    private static final String NUMBERING = "word/numbering.xml";

    private static final String DOCUMENT = "word/document.xml";

    private static final Pattern LABELS = Pattern.compile("<w:lvlText w:val=\"([^%\"]+)\"");

    private static final Pattern REFERENCES = Pattern.compile("<w:numId w:val=\"(\\d+)\"");

    @ParameterizedTest
    @CsvSource({"0,0", "1,ㄱ", "14,ㅎ", "15,ㄱㄱ", "28,ㄱㅎ", "29,ㄴㄱ", "211,ㄱㄱㄱ"})
    void writesTheExactLabelBeyondTheNativeCounterRange(int start, String label) {
        DocxArchive original = archive(number(FIRST_LIST, start), paragraph(4, FIRST_LIST, "Text."));
        assertEquals(List.of(label + "."), labels(new FixedKoreanLabels().applied(original)));
    }

    @Test
    void advancesOnlyKoreanItemsAndRestartsEachOriginalList() {
        String document = paragraph(4, FIRST_LIST, "First.") + paragraph(5, FIRST_LIST, "Nested.")
            + paragraph(4, FIRST_LIST, "Second.") + paragraph(4, "20", "Restart.");
        DocxArchive original = archive(number(FIRST_LIST, LAST_SINGLE) + number("20", 1), document);
        DocxArchive fixed = new FixedKoreanLabels().applied(original);
        assertEquals(List.of("ㅎ.", "ㄱㄱ.", "ㄱ."), labels(fixed));
        assertEquals(
            List.of("21", FIRST_LIST, "22", "23"),
            REFERENCES.matcher(fixed.text(DOCUMENT)).results().map(found -> found.group(1)).toList()
        );
    }

    @Test
    void preservesParagraphMarkupAndUnrelatedArchiveParts() {
        String document = paragraph(4, FIRST_LIST, "&lt;unchanged&gt;")
            .replace("</w:p>", "<w:bookmarkEnd w:id=\"7\" /></w:p>");
        DocxArchive original = archive(number(FIRST_LIST, FIRST_DOUBLE), document);
        DocxArchive fixed = new FixedKoreanLabels().applied(original);
        assertEquals(
            original.text(DOCUMENT).replace("w:numId w:val=\"10\"", "w:numId w:val=\"11\""), fixed.text(DOCUMENT)
        );
        assertArrayEquals(original.parts().get("opaque.bin"), fixed.parts().get("opaque.bin"));
    }

    @Test
    void leavesAlreadyGeneratedLabelsAndDefinitionsUnchanged() {
        DocxArchive original = archive(
            number(FIRST_LIST, LAST_SINGLE), paragraph(4, FIRST_LIST, "First.") + paragraph(4, FIRST_LIST, "Second.")
        );
        FixedKoreanLabels correction = new FixedKoreanLabels();
        DocxArchive first = correction.applied(original);
        DocxArchive second = correction.applied(first);
        assertEquals(first.text(DOCUMENT), second.text(DOCUMENT));
        assertEquals(first.text(NUMBERING), second.text(NUMBERING));
    }

    @Test
    void defaultsToTheFirstOrdinalWhenNoStartOverrideIsPresent() {
        String number = "<w:num w:numId=\"10\"><w:abstractNumId w:val=\"9992\" /></w:num>";
        assertEquals(
            List.of("ㄱ."), labels(new FixedKoreanLabels().applied(archive(number, paragraph(4, FIRST_LIST, "Text."))))
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3, 5, 6})
    void leavesOtherLevelsUnchanged(int level) {
        DocxArchive original = archive(number(FIRST_LIST, 1), paragraph(level, FIRST_LIST, "Text."));
        DocxArchive fixed = new FixedKoreanLabels().applied(original);
        assertEquals(original.text(DOCUMENT), fixed.text(DOCUMENT));
        assertEquals(original.text(NUMBERING), fixed.text(NUMBERING));
    }

    @Test
    void leavesUnrelatedNumberingAndUnnumberedParagraphsAlone() {
        String numbers = number(FIRST_LIST, 1).replace("w:val=\"9992\"", "w:val=\"77\"");
        DocxArchive original = archive(
            numbers, paragraph(4, FIRST_LIST, "Other list.") + "<w:p><w:r><w:t>Plain.</w:t></w:r></w:p>"
        );
        assertEquals(original.text(DOCUMENT), new FixedKoreanLabels().applied(original).text(DOCUMENT));
    }

    @ParameterizedTest
    @ValueSource(strings = {NUMBERING, DOCUMENT})
    void leavesAnArchiveMissingANecessaryPartAlone(String missing) {
        Map<String, byte[]> parts = archive(number(FIRST_LIST, 1), paragraph(4, FIRST_LIST, "Text.")).parts();
        parts.remove(missing);
        DocxArchive original = new DocxArchive(parts);
        assertEquals(parts, new FixedKoreanLabels().applied(original).parts());
    }

    @Test
    void leavesAnUnclosedNumberingPartAlone() {
        DocxArchive original = archive(number(FIRST_LIST, 1), paragraph(4, FIRST_LIST, "Text."));
        DocxArchive unclosed = original.with(NUMBERING, original.text(NUMBERING).replace("</w:numbering>", ""));
        assertEquals(unclosed.text(DOCUMENT), new FixedKoreanLabels().applied(unclosed).text(DOCUMENT));
    }

    private static DocxArchive archive(String numbers, String document) {
        return new DocxArchive(
            Map.of(
                NUMBERING, ("<w:numbering>" + numbers + "</w:numbering>").getBytes(StandardCharsets.UTF_8),
                DOCUMENT, ("<w:document>" + document + "</w:document>").getBytes(StandardCharsets.UTF_8),
                "opaque.bin", new byte[] {1, 2, 3}
            )
        );
    }

    private static String number(String identifier, int start) {
        return "<w:num w:numId=\"" + identifier + "\"><w:abstractNumId w:val=\"9992\" />"
            + "<w:lvlOverride w:ilvl=\"4\"><w:startOverride w:val=\"" + start + "\" /></w:lvlOverride></w:num>";
    }

    private static String paragraph(int level, String number, String text) {
        return "<w:p><w:pPr><w:numPr><w:ilvl w:val=\"" + level + "\" /><w:numId w:val=\"" + number
            + "\" /></w:numPr></w:pPr><w:r><w:t>" + text + "</w:t></w:r></w:p>";
    }

    private static List<String> labels(DocxArchive archive) {
        return LABELS.matcher(archive.text(NUMBERING)).results().map(label -> label.group(1)).toList();
    }
}

package eu.ciechanowiec.adocent.rule.source.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * DOCX run properties preserve raised characters without applying historical tracked formatting.
 */
class OfficeRunTest {

    @ParameterizedTest
    @CsvSource({"superscript,^16^", "baseline,16", "subscript,16"})
    void appliesTheCurrentVerticalAlignmentToEveryTextPiece(String alignment, String expected) {
        String run = "<w:r><w:rPr><w:vertAlign w:val=\"" + alignment
            + "\"/></w:rPr><w:t>1</w:t><w:t>6</w:t></w:r>";
        assertEquals(expected, text(run));
    }

    @Test
    void ignoresAFormerSuperscriptProperty() {
        String run = """
            <w:r><w:rPr><w:rPrChange><w:rPr><w:vertAlign w:val="superscript"/></w:rPr></w:rPrChange></w:rPr>
            <w:t>212</w:t></w:r>
            """;
        assertEquals("212", text(run));
    }

    @ParameterizedTest
    @ValueSource(strings = {"A1", "1,2", "1+2", "1/2"})
    void keepsDigitsInMixedSuperscriptRunsDistinctFromOrdinaryDigits(String value) {
        String run = "<w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr><w:t>"
            + value + "</w:t></w:r>";
        String extracted = text(run);
        assertEquals("^" + value + "^", extracted);
        assertFalse(SuperscriptText.comparable(extracted).contains(SuperscriptText.comparable("1")));
    }

    @Test
    void preservesBreaksAndTabsAndLeavesEmptySuperscriptsEmpty() {
        assertEquals(
            "one two three four", text(
                "<w:r><w:t>one</w:t><w:br/><w:t>two</w:t>"
                    + "<w:tab/><w:t>three</w:t><w:cr/><w:t>four</w:t></w:r>"
            )
        );
        assertEquals("", text("<w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr></w:r>"));
    }

    @SneakyThrows
    private static String text(String run) {
        String document = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
            + "<w:p>" + run + "</w:p></w:document>";
        List<DocumentParagraph> paragraphs = new XmlText(document).styled();
        return XmlText.joined(paragraphs.stream().map(DocumentParagraph::text).toList());
    }
}

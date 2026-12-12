package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.numbering.NumberingPart;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A table standing in a list item is indented with the item, carries its marker and numbers nothing
 * it holds.
 */
class ListTableTest {

    @Test
    void indentsATableInAListItemAsFarAsTheTextOfTheItem(@TempDir Path root) {
        String body = WrittenDocx.article(
            root,
            "<itemizedlist><listitem><simpara>a</simpara><itemizedlist><listitem><informaltable><tgroup cols=\"1\">"
                + "<colspec colwidth=\"1*\"/><tbody><row><entry><simpara>c</simpara></entry></row></tbody></tgroup>"
                + "</informaltable></listitem></itemizedlist></listitem></itemizedlist>"
        ).body();
        assertTrue(
            body.contains(
                "<w:tblW w:type=\"pct\" w:w=\"5000\" /><w:jc w:val=\"left\" /><w:tblInd w:w=\"1440\" w:type=\"dxa\" />"
                    + "<w:tblLayout w:type=\"fixed\" />"
            ),
            body
        );
    }

    @Test
    void numbersNeitherTheCaptionNorTheCellsOfATableInAListItem(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><table><title>Caption</title><tgroup cols=\"1\"><tbody><row><entry>"
                + "<simpara>c</simpara></entry></row></tbody></tgroup></table><simpara>after</simpara></listitem>"
                + "</orderedlist>"
        ).body();
        List<String> lines = body.lines().map(String::strip).map(
            line -> line.substring(0, line.indexOf("</w:pPr>") + "</w:pPr>".length()) + line.replaceAll("<[^>]*>", "")
        ).toList();
        assertEquals(
            List.of(
                "<w:p><w:pPr><w:pStyle w:val=\"Compact\" /></w:pPr>Caption",
                "<w:p><w:pPr><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"" + NumberingPart.UNMARKED
                    + "\" /></w:numPr></w:pPr>after"
            ),
            List.of(lines.getFirst(), lines.getLast())
        );
        assertTrue(
            body.contains("<w:tblW w:type=\"auto\" w:w=\"0\" /><w:jc w:val=\"left\" /><w:tblInd w:w=\"720\""), body
        );
        assertTrue(body.contains("<w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:t xml:space=\"preserve\">c<"), body);
    }
}

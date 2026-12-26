package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A bibliography is written as a section at the outermost place of the outline, and its entries as
 * paragraphs.
 */
class BibliographyTest {

    @Test
    void writesABibliographyAsAFirstLevelHeadingWhereverItStands(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<section><title>A</title><section><title>B</title><bibliography><title>Sources</title>"
                + "<simpara>s</simpara></bibliography></section></section>"
        ).body();
        assertEquals(List.of("Heading1 A", "Heading2 B", "Heading1 Sources", "FirstParagraph s"), paragraphs(body));
    }

    @Test
    void standsTheSectionsAfterABibliographyOneLevelFurtherOut(@TempDir Path root) {
        String body = WrittenDocx.article(
            root,
            "<bibliography><title>Sources</title></bibliography><section><title>A</title><section><title>B</title>"
                + "<section><title>C</title></section></section></section><section><title>D</title></section>"
        ).body();
        assertEquals(
            List.of("Heading1 Sources", "Heading1 A", "Heading1 B", "Heading2 C", "Heading1 D"), paragraphs(body)
        );
    }

    @Test
    void writesAnUntitledBibliographyUnderAHeadingThatHoldsNothing(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<bibliography><simpara>s</simpara></bibliography>").body();
        assertEquals(List.of("Heading1 ", "FirstParagraph s"), paragraphs(body));
    }

    @Test
    void writesATitledDivisionAsASectionAndLeavesOutAnUntitledOne(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<bibliography xml:id=\"b\"><title>Sources</title><bibliodiv><bibliomixed>dropped</bibliomixed>"
                + "</bibliodiv><bibliodiv><title>Books</title><bibliomixed>kept</bibliomixed></bibliodiv>"
                + "</bibliography>"
        ).body();
        assertEquals(List.of("Heading1 Sources", "Heading1 Books", "FirstParagraph kept"), paragraphs(body));
    }

    @Test
    void writesAMiscellaneousPartOfAnEntryAsAParagraphOfItsOwn(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<bibliography><title>S</title><bibliodiv><title>D</title><bibliomixed>Mixed <bibliomset>"
                + "<title>Gone</title> by X</bibliomset>. <bibliomisc><anchor xml:id=\"r\"/>[r] Misc.</bibliomisc>"
                + " after"
                + "</bibliomixed></bibliodiv></bibliography>"
        ).body();
        assertEquals(
            List.of("Heading1 S", "Heading1 D", "FirstParagraph Mixed by X.", "BodyText [r] Misc.", "BodyText after"),
            paragraphs(body)
        );
    }

    /*
     * Each paragraph of a body, as its style and its text.
     */
    private static List<String> paragraphs(String body) {
        return body.lines().filter(line -> line.contains("<w:p>")).map(
            line -> line.replaceAll(".*<w:pStyle w:val=\"([^\"]*)\" />.*", "$1") + " " + line.replaceAll("<[^>]*>", "")
                .strip()
        ).toList();
    }
}

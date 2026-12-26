package eu.ciechanowiec.adocent.convert.docx;

import static eu.ciechanowiec.adocent.convert.docx.WordReading.left;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.convert.rendering.SourceDocument;
import eu.ciechanowiec.adocent.convert.tree.CitationTree;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Page breaks and thematic breaks reach a converted DOCX as the breaks a word processor draws.
 */
class MarkedBreaksTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final Pattern MARKERS = Pattern.compile("<anchor xml:id=\"(adocentbreak[a-z]+\\d+)\"/>");

    private static final String PAGE = "<w:br w:type=\"page\" />";

    private static final String SOURCE = """
        = Breaks

        First.

        '''

        Second.

        <<<

        Third.

        [source,text]
        ----
        <<<
        '''
        ----
        """;

    private static final String RULE = "<w:pBdr><w:bottom w:val=\"single\"";

    @Test
    void marksEveryBreakTheRendererWritesByItsKindAndInItsOrder(@TempDir Path root) {
        String rendered = rendered(root);
        String marked = MarkedBreaks.of(rendered).marked(rendered);
        assertEquals(
            List.of("adocentbreakrule0", "adocentbreakpage1"),
            MARKERS.matcher(marked).results().map(found -> found.group(1)).toList()
        );
        assertFalse(marked.contains("<?asciidoc-hr?>") || marked.contains("<?asciidoc-pagebreak?>"), marked);
        assertTrue(marked.contains("&lt;&lt;&lt;\n'''"), marked);
    }

    @Test
    void namesItsBookmarksApartFromWhatTheDocumentAlreadySays() {
        String docbook = "<simpara>adocentbreak and adocentbreakx</simpara><simpara><?asciidoc-hr?></simpara>";
        MarkedBreaks breaks = MarkedBreaks.of(docbook);
        assertEquals("adocentbreakxx", breaks.prefix());
        assertTrue(breaks.marked(docbook).contains("xml:id=\"adocentbreakxxrule0\""));
    }

    @Test
    void writesEachMarkerAsItsBreakKeepingTheStyleAndListOfItsParagraph() {
        String written = written();
        assertTrue(
            written.startsWith(
                "<w:p /><w:p><w:r><w:t>Kept.</w:t></w:r></w:p><w:p><w:pPr><w:pStyle w:val=\"BodyText\" /><w:spacing"
            ), written
        );
        assertTrue(written.contains("<w:pPr><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"7\" /></w:numPr>" + RULE));
        assertTrue(
            written.endsWith(
                "<w:p><w:pPr>" + RULE + " w:sz=\"6\" w:space=\"1\" w:color=\"B4C1D4\" />"
                    + "</w:pBdr><w:spacing w:before=\"0\" w:after=\"240\" w:line=\"120\" w:lineRule=\"exact\" />"
                    + "</w:pPr></w:p>"
            )
        );
        assertEquals(1, Pattern.compile(Pattern.quote(PAGE)).matcher(written).results().count());
        assertFalse(written.contains("adocentbreak"), written);
        assertFalse(written.contains("w:val=\"both\""), written);
    }

    @Test
    void leavesADocumentWithoutBreaksAsItIs() {
        String xml = "<w:p><w:r><w:t>adocentbrea</w:t></w:r></w:p>";
        assertEquals(xml, new MarkedBreaks("adocentbreak").applied(xml));
    }

    @Test
    void breaksThePageAndRulesTheTextOfARealConversion(@TempDir Path root) {
        String xml = new ConversionFixture(root, "marked-breaks").formatted().text(DOCUMENT);
        int rule = xml.indexOf(RULE);
        int page = xml.indexOf(PAGE);
        assertTrue(xml.indexOf("Before the rule.") < rule && rule < xml.indexOf("After the rule"), xml);
        assertTrue(xml.indexOf("before the page break.") < page && page < xml.indexOf("After the page break."), xml);
        assertTrue(xml.lastIndexOf(RULE) > xml.indexOf("An item."), xml);
        List<CodeBlockArea> areas = CodeBlockArea.in(xml);
        CodeBlockArea item = areas.stream().filter(area -> "An item.".equals(area.text())).findFirst().orElseThrow();
        CodeBlockArea ruled = areas.getLast();
        assertEquals(1, ruled.paragraph().getElementsByTagName("w:pBdr").getLength());
        assertEquals(left(item), left(ruled));
        assertTrue(left(ruled) > 0);
        assertFalse(xml.contains("adocentbreak"), xml);
    }

    private static String rendered(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        SafePath path = workspace.written("breaks.adoc", SOURCE);
        return new DocbookText(
            new SourceDocument(path), new CitationTree(new CitationReading(workspace.parsed(path)))
        ).rendered();
    }

    /*
     * An empty paragraph, a paragraph of text, and three markers: one in a styled paragraph, one in a
     * list, and one in a paragraph that declares nothing.
     */
    private static String written() {
        String empty = "<w:p />";
        String text = "<w:p><w:r><w:t>Kept.</w:t></w:r></w:p>";
        String page = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /><w:jc w:val=\"both\" /></w:pPr>"
            + "<w:bookmarkStart w:id=\"1\" w:name=\"adocentbreakpage0\" /><w:bookmarkEnd w:id=\"1\" /></w:p>";
        String rule = "<w:p><w:pPr><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"7\" /></w:numPr></w:pPr>"
            + "<w:bookmarkStart w:id=\"2\" w:name=\"adocentbreakrule1\" /><w:bookmarkEnd w:id=\"2\" /></w:p>";
        String bare = "<w:p><w:bookmarkStart w:id=\"3\" w:name=\"adocentbreakrule2\" /></w:p>";
        return new MarkedBreaks("adocentbreak").applied(empty + text + page + rule + bare);
    }
}

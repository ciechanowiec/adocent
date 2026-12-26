package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlTree;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/**
 * The text of a page is as wide as the page less its margins, in whole points.
 */
class TextWidthTest {

    private static final long A4 = 469;

    private static final String OPENING = "<w:sectPr xmlns:w=\"" + WordNamespaces.MAIN + "\">";

    @Test
    void measuresThePageLessItsLeftAndRightMarginsInWholePointsRoundedDown() {
        Element layout = layout(
            "<w:pgSz w:w=\"11906\" w:h=\"16838\" /><w:pgMar w:top=\"1440\" w:right=\"1080\" w:left=\"1440\" />"
        );
        assertEquals(new TextWidth(A4), TextWidth.of(layout));
    }

    @Test
    void leavesTheTextOfALayoutThatSetsNoPageOrNoMarginsTheWidthOfNone() {
        assertEquals(TextWidth.UNSET, TextWidth.of(layout("<w:pgSz w:w=\"11906\" w:h=\"16838\" />")));
        assertEquals(TextWidth.UNSET, TextWidth.of(layout("<w:pgMar w:right=\"1080\" w:left=\"1440\" />")));
    }

    @Test
    void refusesAMarginThatIsNoNumberOfTwips() {
        Element layout = layout("<w:pgSz w:w=\"11906\" /><w:pgMar w:right=\"wide\" w:left=\"1440\" />");
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> TextWidth.of(layout));
        assertEquals(
            "The reference document sets the page attribute right to wide, which is no number of twips",
            refusal.getMessage()
        );
    }

    private static Element layout(String properties) {
        return XmlTree.root((OPENING + properties + "</w:sectPr>").getBytes(StandardCharsets.UTF_8), "a layout");
    }
}

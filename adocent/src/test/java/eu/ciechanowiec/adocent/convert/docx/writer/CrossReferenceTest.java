package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A cross reference links to its target by the text the target is referred to by.
 */
class CrossReferenceTest {

    private static final String TARGETS = "<section xml:id=\"s\"><title>Sec <emphasis>one</emphasis></title>"
        + "<simpara xml:id=\"p\">P <anchor xml:id=\"an\" xreflabel=\"Label A\"/></simpara>"
        + "<section xml:id=\"t\"/></section>";

    @Test
    void refersToASectionByTheTextItsTitleHoldsDirectlyWithoutTrimmingIt(@TempDir Path root) {
        assertEquals(
            "<w:hyperlink w:anchor=\"s\">" + link("Sec") + link(" ") + "</w:hyperlink>", reference(root, "s")
        );
    }

    @Test
    void refersToATargetCarryingALabelByItsLabel(@TempDir Path root) {
        assertEquals("<w:hyperlink w:anchor=\"an\">" + link("Label A") + "</w:hyperlink>", reference(root, "an"));
    }

    @Test
    void refersToAnUntitledKindOfTargetByTheNameOfItsElement(@TempDir Path root) {
        assertEquals("<w:hyperlink w:anchor=\"p\">" + link("simpara_title") + "</w:hyperlink>", reference(root, "p"));
    }

    @Test
    void refersToATitledKindOfTargetWithoutATitleAndToAMissingTargetByQuestionMarks(@TempDir Path root) {
        assertEquals("<w:hyperlink w:anchor=\"t\">" + link("???") + "</w:hyperlink>", reference(root, "t"));
        assertEquals("<w:hyperlink w:anchor=\"none\">" + link("???") + "</w:hyperlink>", reference(root, "none"));
    }

    @Test
    void readsALinkToATargetWithoutTextAsItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<simpara><link linkend=\"_x\"/></simpara>").body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr><w:hyperlink"
                + " w:anchor=\"Xa532fea85b26fa6eea03db6aa3984579acd0189\">" + link("#_x") + "</w:hyperlink></w:p>\n",
            body
        );
    }

    @Test
    void refusesALinkNamingNoDestination(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> WrittenDocx.article(root, "<simpara><link>x</link></simpara>")
        );
        assertEquals("The DocBook holds a <link> that names neither an address nor a target", refusal.getMessage());
    }

    @Test
    void refusesACrossReferenceNamingNoTarget(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> WrittenDocx.article(root, "<simpara><xref/></simpara>")
        );
        assertEquals("The DocBook holds an <xref> that names no target", refusal.getMessage());
    }

    private static String link(String text) {
        return "<w:r><w:rPr><w:rStyle w:val=\"Hyperlink\" /></w:rPr><w:t xml:space=\"preserve\">" + text
            + "</w:t></w:r>";
    }

    /*
     * The link a cross reference to one identifier is written as, standing before the targets.
     */
    private static String reference(Path root, String identity) {
        String body = WrittenDocx.article(root, "<simpara><xref linkend=\"" + identity + "\"/></simpara>" + TARGETS)
            .body();
        String opening = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";
        int start = body.indexOf(opening) + opening.length();
        return body.substring(start, body.indexOf("</w:p>", start));
    }
}

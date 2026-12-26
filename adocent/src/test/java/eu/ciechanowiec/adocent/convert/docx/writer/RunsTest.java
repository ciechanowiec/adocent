package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.content.QuoteMark;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Running text is split into runs the way the corrections of a conversion find it.
 */
class RunsTest {

    private static final String NO_BREAK = Character.toString(0xA0);

    private static final String SPACE = "<w:r><w:t xml:space=\"preserve\"> </w:t></w:r>";

    private static final String ITALIC = "<w:rPr><w:i /><w:iCs /></w:rPr>";

    @Test
    void joinsWordsAroundSingleSpacesButNotASpaceBesideFormatting(@TempDir Path root) {
        assertEquals(
            text("Body prose with") + SPACE + "<w:r>" + ITALIC + "<w:t xml:space=\"preserve\">em</w:t></w:r>" + text(
                ","
            ),
            runs(root, "Body prose with <emphasis>em</emphasis>,")
        );
    }

    @Test
    void writesALineEndOfTheSourceAsASpaceOfItsOwn(@TempDir Path root) {
        assertEquals(text("one") + SPACE + text("two"), runs(root, "one\ntwo"));
    }

    @Test
    void writesALineBreakWithoutTheSpacesAroundItAndWithoutFormatting(@TempDir Path root) {
        assertEquals(
            "<w:r>" + ITALIC + "<w:t xml:space=\"preserve\">c</w:t></w:r><w:r><w:br /></w:r>"
                + "<w:r>" + ITALIC + "<w:t xml:space=\"preserve\">d</w:t></w:r>",
            runs(root, "<emphasis>c <?asciidoc-br?>\nd</emphasis>")
        );
    }

    @Test
    void formatsEmphasisByItsRole(@TempDir Path root) {
        assertEquals(
            "<w:r><w:rPr><w:b /><w:bCs /><w:strike /><w:u w:val=\"single\" /></w:rPr>"
                + "<w:t xml:space=\"preserve\">k</w:t></w:r>",
            runs(
                root,
                "<emphasis role=\"strikethrough\"><emphasis role=\"underline\"><emphasis role=\"bold\">k</emphasis>"
                    + "</emphasis></emphasis>"
            )
        );
    }

    @Test
    void setsCodeInsideALinkAsCodeAndBoldLinkTextAsBoldLinkText(@TempDir Path root) {
        String runs = runs(
            root, "<link xl:href=\"http://x.y\"><literal>c</literal></link><emphasis role=\"strong\">"
                + "<link xl:href=\"http://x.y\">g</link></emphasis>"
        );
        assertEquals(
            "<w:hyperlink r:id=\"rId49\"><w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr>"
                + "<w:t xml:space=\"preserve\">c</w:t></w:r></w:hyperlink><w:hyperlink r:id=\"rId49\"><w:r><w:rPr>"
                + "<w:rStyle w:val=\"Hyperlink\" /><w:b /><w:bCs /></w:rPr><w:t xml:space=\"preserve\">g</w:t></w:r>"
                + "</w:hyperlink>",
            runs
        );
    }

    @Test
    void readsCodeAsAllItsTextWithEverySpaceCharacterStretchAsOneSpace(@TempDir Path root) {
        assertEquals(
            "<w:r><w:rPr><w:rStyle w:val=\"VerbatimChar\" /></w:rPr><w:t xml:space=\"preserve\">x y z</w:t></w:r>",
            runs(root, "<literal> x " + NO_BREAK + " <emphasis>y</emphasis>\tz </literal>")
        );
    }

    @Test
    void writesEmptyCodeAsNothingThatStillKeepsTheSpacesAroundItApart(@TempDir Path root) {
        assertEquals(text("a") + SPACE + SPACE + text("b"), runs(root, "a <literal></literal> b"));
    }

    @Test
    void quotesWithDoubleMarksAndWithSingleMarksInsideAQuotation(@TempDir Path root) {
        assertEquals(
            text(QuoteMark.DOUBLE.opening() + "a") + SPACE + text(
                QuoteMark.SINGLE.opening() + "b" + QuoteMark.SINGLE.closing()
            )
                + text(QuoteMark.DOUBLE.closing()),
            runs(root, "<quote>a <quote>b</quote></quote>")
        );
    }

    @Test
    void keepsTextOnBothSidesOfAnIndexEntryApart(@TempDir Path root) {
        assertEquals(
            text("and") + SPACE + SPACE + text("here."),
            runs(root, "and <indexterm><primary>p</primary></indexterm> here.")
        );
    }

    @Test
    void readsASecondReferenceToAFootnoteAsNothing(@TempDir Path root) {
        assertEquals(text("again and"), runs(root, "again <footnoteref linkend=\"n\"/> and"));
    }

    @Test
    void keepsKeyCombinationsAndMenuChoicesTogetherAndSplicesSingleKeys(@TempDir Path root) {
        assertEquals(
            text("a F11 b") + SPACE + text("Ctrl+") + SPACE + text("A &gt; B") + SPACE + text("OK"),
            runs(
                root,
                "a <keycap>F11</keycap> b <keycombo><keycap>Ctrl</keycap><keycap><emphasis>x</emphasis></keycap>"
                    + "</keycombo> <menuchoice><guimenu>A</guimenu> <guimenuitem>B</guimenuitem></menuchoice>"
                    + " <guibutton>OK</guibutton>"
            )
        );
    }

    @Test
    void bookmarksAPhraseWithAnIdentifierAndGroupsOneWithARole(@TempDir Path root) {
        String runs = runs(root, "<phrase role=\"r\">a</phrase>b <phrase>c</phrase> <phrase xml:id=\"p\">d</phrase>");
        assertEquals(
            text("a") + text("b c") + SPACE + "<w:bookmarkStart w:id=\"49\" w:name=\"p\" />" + text("d")
                + "<w:bookmarkEnd w:id=\"49\" />",
            runs
        );
    }

    @Test
    void numbersABookmarkOnlyOnceTheNoteInsideItIsNumbered(@TempDir Path root) {
        String runs = runs(root, "<phrase xml:id=\"p\">x<footnote><simpara>n</simpara></footnote></phrase>");
        assertTrue(runs.startsWith("<w:bookmarkStart w:id=\"50\" w:name=\"p\" />"), runs);
        assertTrue(runs.contains("<w:footnoteReference w:id=\"49\" />"), runs);
    }

    private static String text(String text) {
        return "<w:r><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }

    /*
     * The runs of the one paragraph of an article holding the given running text.
     */
    private static String runs(Path root, String text) {
        String body = WrittenDocx.article(root, "<simpara>" + text + "</simpara>").body();
        String opening = "    <w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";
        return body.substring(opening.length(), body.lastIndexOf("</w:p>"));
    }
}

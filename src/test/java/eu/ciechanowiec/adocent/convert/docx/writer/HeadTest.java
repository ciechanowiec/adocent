package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureHeaders;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The head of a document is written above its table of contents and carried in its properties.
 */
class HeadTest {

    private static final String AUTHOR = """
        <author>
        <personname>
        <firstname>Herman</firstname>
        <surname>Ciechanowiec</surname>
        </personname>
        <email>herman@ciechanowiec.eu</email>
        </author>
        """;

    private static final String DOCUMENT = "word/document.xml";

    @Test
    void writesTheTitleAuthorAndDateAsParagraphsLaidOutOverLines(@TempDir Path root) {
        String document = WrittenDocx.article(
            root, "<info><title>T</title><subtitle>S</subtitle>" + AUTHOR + "<authorinitials>HC</authorinitials>"
                + "<date>2026-12-05</date><revhistory/></info>"
        ).text(DOCUMENT);
        String byline = run("Herman") + run(" ") + run("Ciechanowiec herman@ciechanowiec.eu");
        assertTrue(
            document.contains(
                "<w:body>\n" + head("Title", run("T")) + head("Subtitle", run("S")) + head("Author", byline)
                    + head("Date", run("2026-12-05")) + "    <w:sdt>"
            ),
            document
        );
    }

    @Test
    void namesEveryAuthorOfAGroupAsCreator(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<info><authorgroup>" + AUTHOR + "<author><personname><firstname>Anna</firstname></personname>"
                + "</author></authorgroup><orgname>Org</orgname></info>"
        );
        assertTrue(
            written.text("docProps/core.xml")
                .contains("<dc:creator>Herman Ciechanowiec herman@ciechanowiec.eu; Anna</dc:creator>")
        );
        assertEquals(2, written.text(DOCUMENT).split("w:val=\"Author\"", -1).length - 1);
    }

    @Test
    void titlesTheAbstractInTheLanguageOfTheDocumentAndWritesItBeforeEverythingElse(@TempDir Path root) {
        String document = WrittenDocx.of(
            root, WrittenDocx.OPENING.replace("\"en\"", "\"pl\"") + "<info><title>T<anchor xml:id=\"t\"/></title>"
                + "<abstract><title>Ignored</title><simpara>A<anchor xml:id=\"a\"/></simpara></abstract></info>"
                + WrittenDocx.CLOSING,
            "pl-PL"
        ).text(DOCUMENT);
        assertTrue(
            document.contains(
                """
                            <w:pStyle w:val="AbstractTitle" />
                          </w:pPr>
                          <w:r><w:t xml:space="preserve">Streszczenie</w:t></w:r>
                        </w:p>
                        <w:p><w:pPr><w:pStyle w:val="Abstract" /></w:pPr><w:r><w:t xml:space="preserve">A</w:t>\
                    </w:r><w:bookmarkStart w:id="49" w:name="a" /><w:bookmarkEnd w:id="49" /></w:p>
                    """
            ),
            document
        );
        assertTrue(document.contains("<w:bookmarkStart w:id=\"50\" w:name=\"t\" />"), document);
    }

    @Test
    void readsAnAbstractInTheBodyAsAQuotationAndAsTheAbstract(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<simpara>x</simpara><abstract><simpara>One.</simpara><simpara>Two.</simpara></abstract>"
                + "<simpara>y</simpara>"
        );
        assertTrue(written.text(DOCUMENT).contains("<w:r><w:t xml:space=\"preserve\">Abstract</w:t></w:r>"));
        assertTrue(
            written.body().endsWith(
                """
                    <w:pStyle w:val="BlockText" /></w:pPr><w:r><w:t xml:space="preserve">Two.</w:t></w:r></w:p>
                        <w:p><w:pPr><w:pStyle w:val="FirstParagraph" /></w:pPr><w:r><w:t xml:space="preserve">y\
                    </w:t></w:r></w:p>
                    """
            ),
            written.body()
        );
        assertTrue(written.text("docProps/custom.xml").contains("name=\"abstract\"><vt:lpwstr>One.Two.</vt:lpwstr>"));
    }

    @Test
    void keepsTheAbstractOfTheHeadOverAnAbstractInTheBody(@TempDir Path root) {
        String custom = WrittenDocx.article(
            root,
            "<info><abstract><simpara>Head.</simpara></abstract></info><abstract><simpara>Body.</simpara></abstract>"
        ).text("docProps/custom.xml");
        assertTrue(custom.contains("name=\"abstract\"><vt:lpwstr>Head.</vt:lpwstr>"), custom);
    }

    @Test
    void carriesTheHeadInTheCustomPropertiesInTheOrderOfTheirNames(@TempDir Path root) {
        String custom = WrittenDocx.article(
            root, """
                <info><title>T &amp; U</title><subtitle>S</subtitle><date>D</date><copyright>
                <holder>H</holder>
                <year>2026</year>
                </copyright></info>\
                """
        ).text("docProps/custom.xml");
        assertEquals(
            WordNamespaces.DECLARATION + "<Properties"
                + " xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/custom-properties\""
                + " xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\">"
                + property(2, "copyright", "H 2026") + property(3, "date", "D") + property(4, "subtitle", "S")
                + property(5, "toc-title", "Contents") + "</Properties>",
            custom
        );
    }

    @Test
    void writesTheCorePropertiesAtAFixedMoment(@TempDir Path root) {
        String core = WrittenDocx.article(root, "<info><title>T &amp; <emphasis>U</emphasis></title></info>")
            .text("docProps/core.xml");
        assertTrue(
            core.contains(
                "<dc:title>T &amp; U</dc:title><dc:creator></dc:creator><dc:language>en-US</dc:language>"
                    + "<cp:keywords></cp:keywords><dcterms:created xsi:type=\"dcterms:W3CDTF\">1980-01-01T00:00:00Z"
            ),
            core
        );
    }

    @Test
    void passesOverTheFrontAndBackCoversOfTheHead(@TempDir Path root) {
        new PictureHeaders(root).gif("front.gif", 1, 1);
        String covers = "<cover role=\"front\"><mediaobject><imageobject><imagedata fileref=\"front.gif\"/>"
            + "</imageobject></mediaobject></cover><cover role=\"back\"><mediaobject><imageobject>"
            + "<imagedata fileref=\"front.gif\"/></imageobject></mediaobject></cover>";
        WrittenDocx covered = WrittenDocx.article(root, "<info><title>T</title>" + covers + "</info>");
        assertEquals(
            WrittenDocx.article(root, "<info><title>T</title></info>").text(DOCUMENT), covered.text(DOCUMENT)
        );
        assertFalse(
            covered.names().stream().anyMatch(name -> name.startsWith("word/media/")), covered.names()::toString
        );
    }

    @Test
    void refusesAnElementOfTheHeadItDoesNotKnow(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> WrittenDocx.article(root, "<info><legalnotice/></info>")
        );
        assertEquals(
            "The DOCX writer cannot convert the DocBook element <legalnotice> in the head of the document",
            refusal.getMessage()
        );
    }

    @Test
    void refusesToTitleAnAbstractInALanguageItDoesNotKnow(@TempDir Path root) {
        String docbook = WrittenDocx.OPENING + "<info><abstract><simpara>A</simpara></abstract></info>"
            + WrittenDocx.CLOSING;
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> WrittenDocx.of(root, docbook, "de-DE")
        );
        assertEquals("The DOCX writer cannot title an abstract in the language de-DE", refusal.getMessage());
    }

    private static String property(int number, String name, String value) {
        return "<property fmtid=\"{D5CDD505-2E9C-101B-9397-08002B2CF9AE}\" pid=\"" + number + "\" name=\"" + name
            + "\"><vt:lpwstr>" + value + "</vt:lpwstr></property>";
    }

    private static String head(String style, String runs) {
        return "    <w:p>\n      <w:pPr>\n        <w:pStyle w:val=\"" + style + "\" />\n      </w:pPr>\n      " + runs
            + "\n    </w:p>\n";
    }

    private static String run(String text) {
        return "<w:r><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }
}

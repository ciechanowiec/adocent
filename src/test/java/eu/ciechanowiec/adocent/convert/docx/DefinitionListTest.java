package eu.ciechanowiec.adocent.convert.docx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Lists of definitions are written as term and definition paragraphs, and sets of questions and
 * answers as labelled paragraphs.
 */
class DefinitionListTest {

    private static final String TERM = "<w:p><w:pPr><w:pStyle w:val=\"DefinitionTerm\" /></w:pPr>";

    private static final String DEFINITION = "<w:p><w:pPr><w:pStyle w:val=\"Definition\" /></w:pPr>";

    private static final String END = "</w:p>\n";

    private static final String NEXT = "</w:p>\n    ";

    private static final String RUN = "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    private static final String STRONG
        = "<w:r><w:rPr><w:b /><w:bCs /></w:rPr><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    @Test
    void writesTheTermsOfAnEntryAsOneTermParagraphAndItsBlocksAsDefinitions(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<variablelist><varlistentry><term>\n A \n</term><term>B</term><listitem><simpara>one</simpara>"
                + "<simpara>two</simpara></listitem></varlistentry></variablelist>"
        ).body();
        assertEquals(
            "    " + TERM + RUN.formatted("A; B") + NEXT + DEFINITION + RUN.formatted("one") + NEXT
                + DEFINITION + RUN.formatted("two") + END,
            body
        );
    }

    @Test
    void keepsTheStyleOfABlockInsideADefinition(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<variablelist><varlistentry><term>T</term><listitem><blockquote><simpara>q</simpara></blockquote>"
                + "</listitem></varlistentry></variablelist>"
        ).body();
        assertTrue(body.contains("<w:pStyle w:val=\"BlockText\" /></w:pPr>" + RUN.formatted("q")), body);
    }

    @Test
    void writesNoDefinitionForAnEntryThatDefinesNothing(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<variablelist><varlistentry><term>T</term><listitem/></varlistentry></variablelist>"
        ).body();
        assertEquals("    " + TERM + RUN.formatted("T") + END, body);
    }

    @Test
    void leavesOutTheTitleAndTheIdentifierOfAListOfDefinitions(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<variablelist xml:id=\"dl\"><title>Title</title><varlistentry xml:id=\"e\"><term>T</term>"
                + "<listitem><simpara>d</simpara></listitem></varlistentry></variablelist>"
        ).body();
        assertEquals(
            "    " + TERM + RUN.formatted("T") + NEXT + DEFINITION + RUN.formatted("d") + END, body
        );
    }

    @Test
    void opensAPassageAfterAListOfDefinitions(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><variablelist><varlistentry><term>T</term><listitem><simpara>d</simpara>"
                + "</listitem></varlistentry></variablelist><simpara>after</simpara>"
        ).body();
        assertTrue(
            body.endsWith("<w:pStyle w:val=\"FirstParagraph\" /></w:pPr>" + RUN.formatted("after") + END)
        );
    }

    @Test
    void numbersTheTermOfAListOfDefinitionsStandingInAListItem(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><variablelist><varlistentry><term>T</term><listitem><simpara>d</simpara>"
                + "</listitem></varlistentry></variablelist></listitem></orderedlist>"
        ).body();
        assertTrue(
            body.startsWith(
                "    <w:p><w:pPr><w:pStyle w:val=\"DefinitionTerm\" /><w:numPr><w:ilvl w:val=\"0\" />"
                    + "<w:numId w:val=\"1001\" /></w:numPr></w:pPr>"
            ),
            body
        );
    }

    @Test
    void opensTheFirstParagraphOfAQuestionAndOfAnAnswerWithItsStrongLabel(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<qandaset xml:id=\"qs\"><title>T</title><qandaentry><question><simpara>Why?</simpara></question>"
                + "<answer><simpara>Because.</simpara><simpara>More.</simpara></answer></qandaentry></qandaset>"
        ).body();
        assertEquals(
            List.of(
                STRONG.formatted("Q:") + RUN.formatted(" Why?"), STRONG.formatted("A:") + RUN.formatted(" Because."),
                RUN.formatted("More.")
            ),
            runs(body)
        );
    }

    @Test
    void labelsQuestionsAndAnswersTheSameWayInAPolishDocument(@TempDir Path root) {
        String body = WrittenDocx.of(
            root, WrittenDocx.OPENING.replace("xml:lang=\"en\"", "xml:lang=\"pl\"") + "<qandaset><qandaentry><question>"
                + "<simpara>Dlaczego?</simpara></question><answer><simpara>Bo tak.</simpara></answer></qandaentry>"
                + "</qandaset>" + WrittenDocx.CLOSING, "pl-PL"
        ).body();
        assertEquals(
            List.of(
                STRONG.formatted("Q:") + RUN.formatted(" Dlaczego?"), STRONG.formatted("A:") + RUN.formatted(" Bo tak.")
            ),
            runs(body)
        );
    }

    @Test
    void labelsNothingWhereAQuestionDoesNotOpenWithAParagraph(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<qandaset><qandaentry><question><itemizedlist><listitem><simpara>q</simpara></listitem>"
                + "</itemizedlist></question><answer/></qandaentry></qandaset>"
        ).body();
        assertEquals(List.of(RUN.formatted("q")), runs(body));
    }

    /*
     * The runs of each paragraph of a body.
     */
    private static List<String> runs(String body) {
        return body.lines().map(
            line -> line.substring(
                line.indexOf("</w:pPr>") + "</w:pPr>".length(), line.length()
                    - "</w:p>".length()
            )
        ).toList();
    }
}

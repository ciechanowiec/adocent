package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Admonitions, sidebars and examples are written as their title and what they hold, as body text.
 */
class BoxTest {

    private static final String FIRST = "<w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>";

    private static final String BODY = "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr>";

    private static final String END = "</w:p>\n";

    private static final String NEXT = "</w:p>\n    ";

    private static final String RUN = "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>";

    @Test
    void writesATitledAdmonitionAsItsTitleAndBodyUnderItsIdentifier(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><tip xml:id=\"t\"><title>Title</title><simpara>Tip.</simpara></tip>"
        ).body();
        assertEquals(
            "    " + FIRST + RUN.formatted("a") + "</w:p>\n    <w:bookmarkStart w:id=\"49\" w:name=\"t\" />\n    "
                + BODY
                + RUN.formatted("Title") + NEXT + BODY + RUN.formatted("Tip.")
                + "</w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n",
            body
        );
    }

    @Test
    void writesEveryKindOfAdmonitionAsWhatItHolds(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<note><simpara>n</simpara></note><important><simpara>i</simpara></important>"
                + "<warning><simpara>w</simpara></warning><caution><simpara>c</simpara></caution>"
        ).body();
        assertEquals(
            "    " + FIRST + RUN.formatted("n") + NEXT + BODY + RUN.formatted("i") + NEXT + BODY
                + RUN.formatted("w") + NEXT + BODY + RUN.formatted("c") + END,
            body
        );
    }

    @Test
    void opensNoPassageAfterABox(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara><sidebar><simpara>s</simpara></sidebar><simpara>after</simpara>"
        ).body();
        assertEquals(
            "    " + FIRST + RUN.formatted("a") + NEXT + BODY + RUN.formatted("s") + NEXT + BODY
                + RUN.formatted("after") + END,
            body
        );
    }

    @Test
    void writesATitledExampleAsItsTitleAndBody(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<example><title>Example</title><simpara>Body.</simpara></example>"
        ).body();
        assertEquals(
            "    " + FIRST + RUN.formatted("Example") + NEXT + BODY + RUN.formatted("Body.") + END,
            body
        );
    }

    @Test
    void writesNoTitleOfABoxWhoseTitleHoldsNothing(@TempDir Path root) {
        String body = WrittenDocx.article(root, "<note><title> </title><simpara>n</simpara></note>").body();
        assertEquals("    " + FIRST + RUN.formatted("n") + END, body);
    }

    @Test
    void leavesOutTheTitleAndTheIdentifierOfAnInformalExample(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<informalexample xml:id=\"i\"><title>Title</title><simpara>Body.</simpara></informalexample>"
        ).body();
        assertEquals("    " + FIRST + RUN.formatted("Body.") + END, body);
    }

    @Test
    void setsTheTitleOfABoxInAListCompact(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, "<orderedlist><listitem><sidebar><title>Title</title><simpara>s</simpara></sidebar></listitem>"
                + "</orderedlist>"
        ).body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"Compact\" /><w:numPr><w:ilvl w:val=\"0\" /><w:numId w:val=\"1001\" />"
                + "</w:numPr></w:pPr>" + RUN.formatted("Title")
                + "</w:p>\n    <w:p><w:pPr><w:numPr><w:ilvl w:val=\"0\" />"
                + "<w:numId w:val=\"1000\" /></w:numPr></w:pPr>" + RUN.formatted("s") + END,
            body
        );
    }
}

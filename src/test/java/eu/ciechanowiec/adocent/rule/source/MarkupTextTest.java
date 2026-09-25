package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.CharacterReferences;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A page is read for the text it shows, in one pass per kind of markup.
 *
 * <p>The expressions below are the whole-page reading that the passes replace. The passes give the
 * text those expressions give, on well-formed pages and on pages with elements, comments or tags left
 * open. A page of hundreds of thousands of openings that never close is read too, in a size at which a
 * reading that searched to the end of the page again for each opening could not finish in the time a
 * test is given.
 */
class MarkupTextTest {

    private static final Pattern HIDDEN = Pattern.compile(
        "<(script|style)\\b[^>]*>.*?</\\1\\s*>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    private static final Pattern TAG = Pattern.compile("<[^>]*>", Pattern.DOTALL);

    private static final String SPACE = " ";

    private static final String SHOWN = "<p>The gate is open.</p>";

    private static final int OPENINGS = 250_000;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<html><head><title>Plan</title><style>p { color: red; }</style></head>"
                + "<body><p>The gate is open &amp; lit.</p>"
                + "<script type=\"text/javascript\">if (a < b) { go(); }</script>"
                + "<!-- note --><p>Hall&nbsp;A</p></body></html>",
            "<SCRIPT>one</script ><p>kept</p><Style media=\"all\">two</STYLE\n>tail",
            "<script>a</style>b</script>c<style>d</script>e</style>f",
            "<p>one</p><script>never closed <p>two</p>",
            "<p>one</p><script never closed <p>two</p>",
            "<scripts>shown</scripts><stylesheet>also</stylesheet><script\n>gone</script>",
            "<script><script>inner</script>outer</script>",
            "<!-- open <p>one</p> <!-- two --> three",
            "<!--> odd --> <!---> even -->",
            "a < b and c > d, e < f",
            "one < two",
            "",
            "plain text with &lt;tags&gt;"
        }
    )
    void readsTheTextTheWholePageExpressionsRead(String page) {
        assertEquals(expressed(page), new MarkupText(page).visible());
    }

    @Test
    void readsManyScriptsThatNeverCloseInOnePass() {
        String page = "<script>".repeat(OPENINGS) + SHOWN;
        assertEquals("The gate is open.", new MarkupText(page).visible().strip());
    }

    @Test
    void readsManyTagOpeningsThatNeverCloseInOnePass() {
        String script = "if (a < b) run();\n".repeat(OPENINGS);
        assertEquals(SPACE + script, new MarkupText("<script>" + script).visible());
    }

    @Test
    void readsManyCommentsThatNeverCloseInOnePass() {
        String page = "<p>open</p>" + "<!--".repeat(OPENINGS);
        assertEquals(SPACE + "open" + SPACE + "<!--".repeat(OPENINGS), new MarkupText(page).visible());
    }

    private static String expressed(String page) {
        String bare = TAG.matcher(
            COMMENT.matcher(HIDDEN.matcher(page).replaceAll(SPACE)).replaceAll(SPACE)
        ).replaceAll(SPACE);
        return new CharacterReferences(bare).resolved();
    }
}

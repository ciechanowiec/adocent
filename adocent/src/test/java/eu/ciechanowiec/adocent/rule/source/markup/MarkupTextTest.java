package eu.ciechanowiec.adocent.rule.source.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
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

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Art. 21<sup>1</sup>.", "Art. 21<SUP class=\"unit\">1</SUP>.",
            "Art. 21<sup><b>1</b></sup>."
        }
    )
    void keepsExplicitSuperscriptsAttachedToTheirUnitNumber(String page) {
        assertEquals("Art. 21^1^.", new MarkupText(page).visible());
    }

    @Test
    void keepsConsecutiveSuperscriptsAndFootnoteMarkers() {
        assertEquals(
            "word^9^ art. 300^9^^7^", new MarkupText("word<sup>9</sup> art. 300<sup>9</sup><sup>7</sup>").visible()
        );
    }

    @Test
    void preservesWrittenWhitespaceInsideASuperscript() {
        assertEquals("21^1 2^", new MarkupText("21<sup>1 2</sup>").visible());
        assertEquals("21^\n1\n^", new MarkupText("21<sup>\n<b>1</b>\n</sup>").visible());
    }

    @ParameterizedTest
    @ValueSource(strings = {"&nbsp;", "&#160;", "&#xA0;", "&#8239;"})
    void preservesNonbreakingSuperscriptSpacingWithoutExposingOrdinaryDigits(String reference) {
        String visible = new MarkupText("word<sup>1" + reference + "2</sup>").visible();
        String space = new CharacterReferences(reference).resolved();
        assertEquals("word^1" + space + "2^", visible);
        assertFalse(SuperscriptText.comparable(visible).contains(SuperscriptText.comparable("1")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"A1", "1,2", "1+2", "1/2"})
    void keepsDigitsInMixedSuperscriptTextDistinctFromOrdinaryDigits(String text) {
        String visible = new MarkupText("word<sup>" + text + "</sup>").visible();
        assertEquals("word^" + text + "^", visible);
        assertFalse(SuperscriptText.comparable(visible).contains(SuperscriptText.comparable("1")));
    }

    @Test
    void readsUnclosedSuperscriptTagsInOnePass() {
        assertEquals("The gate is open.", new MarkupText("<sup>".repeat(OPENINGS) + SHOWN).visible().strip());
    }

    private static String expressed(String page) {
        String bare = TAG.matcher(
            COMMENT.matcher(HIDDEN.matcher(page).replaceAll(SPACE)).replaceAll(SPACE)
        ).replaceAll(SPACE);
        return new CharacterReferences(bare).resolved();
    }
}

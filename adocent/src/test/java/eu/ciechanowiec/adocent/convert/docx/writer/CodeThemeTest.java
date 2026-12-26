package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.code.Highlighting;
import eu.ciechanowiec.adocent.convert.docx.writer.code.TokenLook;
import eu.ciechanowiec.adocent.convert.docx.writer.code.TokenStyles;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The tokens of highlighted code are set in character styles drawn as the theme of the code draws
 * them.
 */
class CodeThemeTest {

    private static final String KEYWORD = "<w:style w:type=\"character\" w:customStyle=\"1\" w:styleId=\"KeywordTok\">"
        + "<w:name w:val=\"KeywordTok\" /><w:basedOn w:val=\"VerbatimChar\" /><w:rPr><w:b />"
        + "<w:color w:val=\"000000\" /></w:rPr></w:style>";

    @Test
    void drawsTheTokenStylesInTheColorsOfTheGithubTheme() {
        List<String> styles = new CodeTheme(DocbookDocx.DEFAULT_THEME).styles(Highlighting.carried());
        assertEquals(KEYWORD, styles.getFirst());
        assertTrue(styles.contains(style("StringTok", "<w:color w:val=\"dd1144\" />")), styles.toString());
        assertTrue(styles.contains(style("CommentTok", "<w:i /><w:color w:val=\"999988\" />")), styles.toString());
        assertTrue(
            styles.contains(
                style("ErrorTok", "<w:color w:val=\"a61717\" /><w:shd w:val=\"clear\" w:fill=\"e3d2d2\" />")
            ),
            styles.toString()
        );
        assertEquals(
            "<w:style w:type=\"character\" w:customStyle=\"1\" w:styleId=\"NormalTok\"><w:name w:val=\"NormalTok\" />"
                + "<w:basedOn w:val=\"VerbatimChar\" /><w:rPr /></w:style>",
            styles.getLast()
        );
    }

    @Test
    void drawsATokenWithoutAColorOfItsOwnInTheColorOfPlainTextOfADarkTheme() {
        List<String> styles = new CodeTheme("monokai").styles(Highlighting.carried());
        assertTrue(styles.getLast().contains("<w:color w:val=\"f8f8f2\" />"), styles.getLast());
        assertFalse(styles.getLast().contains("w:shd"), styles.getLast());
        assertTrue(styles.getFirst().contains("<w:color w:val=\"66d9ef\" />"), styles.getFirst());
    }

    @Test
    void readsAThemeAPageDoesNotKnowAsTheThemeItFallsBackTo() {
        assertEquals(
            new CodeTheme(DocbookDocx.DEFAULT_THEME).styles(Highlighting.carried()),
            new CodeTheme("nosuchtheme").styles(Highlighting.carried())
        );
    }

    @Test
    void carriesTheTokenStylesAfterTheSourceCodeStyleInTheStylesOfADocument(@TempDir Path root) {
        String styles = WrittenDocx.article(root, "").text("word/styles.xml");
        assertTrue(
            styles.contains("<w:pPr><w:wordWrap w:val=\"off\" /></w:pPr></w:style>" + KEYWORD), styles
        );
    }

    @Test
    void readsTheDeclarationsOfAThemeIntoRunProperties() {
        TokenLook look = TokenLook.of(
            "color: #D14; font-weight: bold;font-style:italic;text-decoration: underline", "t"
        );
        assertEquals("<w:b /><w:i /><w:u w:val=\"single\" /><w:color w:val=\"dd1144\" />", look.properties());
        assertEquals("", TokenLook.of("font-weight: normal; border: 1px", "t").properties());
    }

    @Test
    void drawsATokenWithTheColorOfPlainTextAndNoBackgroundOfPlainText() {
        TokenLook plain = TokenLook.of("color: #f8f8f2;background-color: #272822", "t");
        assertEquals(Optional.of("f8f8f2"), TokenLook.of("font-weight: bold", "t").over(plain).color());
        assertEquals(Optional.empty(), TokenLook.of("background-color: #272822", "t").over(plain).background());
        assertEquals(Optional.of("ffffff"), TokenLook.of("background-color: #fff", "t").over(plain).background());
    }

    @Test
    void refusesAColorThatIsNoHexadecimalColor() {
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> TokenLook.of("color: red", "custom"));
        assertEquals("The Rouge theme custom sets the color red, which is no hexadecimal color", refusal.getMessage());
    }

    @Test
    void setsATokenTypeInTheStyleOfTheNearestTypeAboveItThatIsNamed() {
        TokenStyles styles = TokenStyles.carried();
        assertEquals("StringTok", styles.of("Literal.String.Double"));
        assertEquals("DataTypeTok", styles.of("Name.Class"));
        assertEquals("FunctionTok", styles.of("Name.Function.Magic"));
        assertEquals(TokenStyles.NORMAL, styles.of("Name.Property"));
        assertEquals(TokenStyles.NORMAL, styles.of("Punctuation"));
        assertEquals("Keyword", styles.represented().get("KeywordTok"));
    }

    private static String style(String identity, String properties) {
        return "<w:style w:type=\"character\" w:customStyle=\"1\" w:styleId=\"%1$s\"><w:name w:val=\"%1$s\" />"
            .formatted(identity) + "<w:basedOn w:val=\"VerbatimChar\" /><w:rPr>" + properties + "</w:rPr></w:style>";
    }
}

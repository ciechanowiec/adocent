package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The highlighter of the engine lexes code and reads themes the way a rendered page does.
 */
class RougeTest {

    @Test
    void lexesCodeWithTheLexerAPageHighlightingItsLanguagePicks() {
        assertEquals(
            List.of(
                "Keyword.Type:int", "Text: ", "Name:a", "Text: ", "Operator:=", "Text: ", "Literal.Number.Integer:1",
                "Operator:;"
            ),
            tokens("java", "int a = 1;")
        );
    }

    @Test
    void tellsNoTokensOfCodeAPageSetsAsPlainText() {
        assertEquals(List.of(), tokens("text", "int a;"));
        assertEquals(List.of(), tokens("nosuchlanguage", "int a;"));
    }

    @Test
    void readsTheDeclarationsAThemeRendersForATokenType() {
        Map<String, String> rules = new HashMap<>();
        new Rouge(new AsciidoctorEngine()).themed(
            new ThemeReading("github", List.of("Keyword.Type", "Text", "Name.Property"), rules::put)
        );
        assertEquals("color: #445588;font-weight: bold", rules.get("Keyword.Type"));
        assertEquals("background-color: #f8f8f8", rules.get("Text"));
        assertEquals(rules.get("Text"), rules.get("Name.Property"));
    }

    @Test
    void readsAThemeAPageDoesNotKnowAsTheThemeItFallsBackTo() {
        Map<String, String> known = new HashMap<>();
        Map<String, String> unknown = new HashMap<>();
        Rouge rouge = new Rouge(new AsciidoctorEngine());
        rouge.themed(new ThemeReading("github", List.of("Comment"), known::put));
        rouge.themed(new ThemeReading("nosuchtheme", List.of("Comment"), unknown::put));
        assertEquals(known, unknown);
        assertTrue(String.valueOf(known.get("Comment")).contains("font-style: italic"), known.toString());
    }

    private static List<String> tokens(String language, String code) {
        List<String> tokens = new ArrayList<>();
        new Rouge(new AsciidoctorEngine()).lexed(
            new CodeLexing(language, code, (type, text) -> tokens.add(type + ":" + text))
        );
        return tokens;
    }
}

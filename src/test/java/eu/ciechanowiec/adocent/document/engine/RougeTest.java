package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;
import org.junit.jupiter.api.Test;

/**
 * The highlighter of the engine lexes code and reads themes the way a rendered page does.
 */
class RougeTest {

    private static final String PLAIN = "plain";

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
    void tellsCodeAPageSetsAsPlainTextPlainAndNoTokensOfIt() {
        assertEquals(List.of(PLAIN), tokens("text", "int a;"));
        assertEquals(List.of(PLAIN), tokens("nosuchlanguage", "int a;"));
    }

    @Test
    void tellsCodeOfNoTokenPlain() {
        assertEquals(List.of(PLAIN), tokens("java", ""));
    }

    @Test
    void stopsTheRunOverAnUnansweredRequestWithTheWarningsOfItsParse() {
        List<LogRecord> raised = List.of(
            new LogRecord(Severity.INFO, "noted"), new LogRecord(Severity.WARN, "odd"),
            new LogRecord(Severity.ERROR, "broken")
        );
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> Rouge.required(false, "Rouge told nothing", raised)
        );
        assertEquals("Rouge told nothing, warned: WARN odd; ERROR broken", failure.getMessage());
        assertEquals(
            "Rouge told nothing",
            assertThrows(FailedRunException.class, () -> Rouge.required(false, "Rouge told nothing", List.of()))
                .getMessage()
        );
        Rouge.required(true, "Rouge told nothing", raised);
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
            new CodeLexing(language, code, (type, text) -> tokens.add(type + ":" + text), () -> tokens.add(PLAIN))
        );
        return tokens;
    }
}

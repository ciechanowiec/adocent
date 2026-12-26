package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.code.Highlighting;
import eu.ciechanowiec.adocent.convert.docx.writer.code.TokenLook;
import eu.ciechanowiec.adocent.convert.docx.writer.code.TokenStyles;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Code;
import eu.ciechanowiec.adocent.document.engine.ThemeReading;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Rouge theme code is highlighted in, written as the character styles of its tokens.
 *
 * <p>Each character style takes the style the theme gives the token type it stands for, the way a
 * rendered page reads the theme, and is based on the verbatim character style. A theme the page does
 * not know is read as the theme the page falls back to. The style of plain text, which the page gives
 * the whole block of code, is what every token style without a color of its own is drawn in, and its
 * background is the block's rather than any token's.
 *
 * @param name the name of the theme, such as github
 */
record CodeTheme(String name) {

    private static final String PLAIN = "Text";

    /**
     * Writes the character styles of the tokens, as a styles part carries them.
     *
     * @param highlighting the highlighting whose Rouge reads the theme, with the character styles the
     *                     tokens are set in
     * @return one style a line, in the order the styles are carried
     */
    List<String> styles(Highlighting highlighting) {
        TokenStyles styles = highlighting.styles();
        List<String> tokens = new ArrayList<>(styles.represented().values());
        tokens.add(PLAIN);
        Map<String, String> rules = new HashMap<>();
        highlighting.rouge().themed(new ThemeReading(this.name(), tokens, rules::put));
        TokenLook plain = this.look(rules, PLAIN);
        return styles.represented().entrySet().stream()
            .map(style -> markup(style.getKey(), this.look(rules, style.getValue()).over(plain)))
            .toList();
    }

    private TokenLook look(Map<String, String> rules, String token) {
        return TokenLook.of(
            Optional.ofNullable(rules.get(token)).orElseThrow(
                () -> new FailedRunException("The Rouge theme %s gives no style to %s".formatted(this.name(), token))
            ),
            this.name()
        );
    }

    private static String markup(String identity, TokenLook look) {
        String properties = look.properties();
        return "<w:style w:type=\"character\" w:customStyle=\"1\" w:styleId=\"%1$s\"><w:name w:val=\"%1$s\" />"
            .formatted(identity) + "<w:basedOn w:val=\"" + Code.STYLE + "\" />"
            + (properties.isEmpty() ? "<w:rPr />" : "<w:rPr>" + properties + "</w:rPr>") + "</w:style>";
    }
}

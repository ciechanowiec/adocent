package eu.ciechanowiec.adocent.document;

import java.util.ArrayList;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

/**
 * The highlighter of an engine, which lexes code and reads themes the way a rendered page highlighting
 * its code with the same highlighter does.
 *
 * <p>A request travels as a document attribute of a parse of nothing, which names this highlighter as
 * the highlighter of the page so that the adapter a page highlights with answers it. The parse is an
 * ordinary parse of the engine, so it takes its turn on the runtime as every parse does, and the
 * processor answering the request answers only the parse carrying it.
 *
 * @param engine the engine whose highlighter answers
 */
public record Rouge(AsciidoctorEngine engine) {

    /**
     * Lexes code.
     *
     * @param lexing the code to lex, with what is told its tokens
     */
    public void lexed(CodeLexing lexing) {
        this.asked("adocent-code-lexing", lexing);
    }

    /**
     * Reads the styles one theme gives tokens of code.
     *
     * @param reading the theme and the token types to read, with what is told their styles
     */
    public void themed(ThemeReading reading) {
        this.asked("adocent-theme-reading", reading);
    }

    private void asked(String attribute, Object request) {
        Attributes attributes = Attributes.builder().attribute("source-highlighter", "rouge")
            .attribute(attribute, request).build();
        this.engine().loaded(
            "", Options.builder().safe(SafeMode.SAFE).attributes(attributes).build(), new ArrayList<>()
        );
    }
}

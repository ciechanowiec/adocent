package eu.ciechanowiec.adocent.convert.docx.writer.code;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.engine.CodeLexing;
import eu.ciechanowiec.adocent.document.engine.Rouge;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The highlighting of code, which splits it into tokens the way a rendered page splits it.
 *
 * <p>The code is lexed by the highlighter of the engine that renders the pages of adocent, with the
 * lexer a page picks for the language of the code. Each token is set in the character style its type
 * is assigned, and tokens set in the same style that follow one another are one token. Text a page
 * would set as plain text, because the highlighter knows no lexer for its language or knows it as
 * plain text, is not highlighted at all.
 *
 * @param rouge  the highlighter that lexes the code
 * @param styles the character styles the tokens are set in
 */
public record Highlighting(Rouge rouge, TokenStyles styles) {

    /**
     * Starts the highlighting with the engine documents are rendered with and the styles adocent carries.
     *
     * @return the highlighting
     */
    public static Highlighting carried() {
        return new Highlighting(new Rouge(new AsciidoctorEngine()), TokenStyles.carried());
    }

    /**
     * Splits code into its tokens.
     *
     * @param language the language the code is written in
     * @param code     the code
     * @return the tokens, in order, or nothing when the code is not highlighted
     */
    public Optional<List<CodeToken>> tokens(String language, String code) {
        List<CodeToken> tokens = new ArrayList<>();
        AtomicBoolean plain = new AtomicBoolean();
        this.rouge().lexed(
            new CodeLexing(
                language, code, (type, text) -> joined(tokens, this.styles().of(type), text), () -> plain.set(true)
            )
        );
        return plain.get() ? Optional.empty() : Optional.of(List.copyOf(tokens));
    }

    /*
     * Tokens of types set in the same style that follow one another are one token, the way the
     * tokens of one type that follow one another already are.
     */
    private static void joined(List<CodeToken> tokens, String style, String text) {
        if (!tokens.isEmpty() && tokens.getLast().style().equals(style)) {
            tokens.add(new CodeToken(style, tokens.removeLast().text() + text));
        } else {
            tokens.add(new CodeToken(style, text));
        }
    }
}

package eu.ciechanowiec.adocent.document.engine;

import java.util.function.BiConsumer;

/**
 * One piece of code handed to {@link Rouge} to be lexed the way a rendered page lexes it.
 *
 * <p>The Ruby side reads the language and the code, picks the lexer a page picks for that language,
 * and tells the tokens the qualified name of the type and the text of every token, in order. It tells
 * the plain answer instead when a page would set the code as plain text, because the highlighter
 * knows no lexer for the language or knows it as plain text, and when the code holds no token at all,
 * so that every request is answered one way or the other.
 *
 * @param language the language the code is written in, as the source names it
 * @param code     the code
 * @param tokens   what is told the type and the text of each token
 * @param plain    what is told that the code is set as plain text
 */
public record CodeLexing(String language, String code, BiConsumer<String, String> tokens, Runnable plain) {
}

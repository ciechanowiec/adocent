package eu.ciechanowiec.adocent.languagetool;

import java.util.List;
import java.util.regex.Pattern;
import org.languagetool.JLanguageTool;

/**
 * A sentence whose whole tokens hold no character a regular expression reads as syntax.
 *
 * <p>A few LanguageTool pattern rules build a regular expression out of the text of a token they
 * matched, without quoting it. The Polish rhyme rule is one: it compiles the ending of one word to
 * look for the same ending in the next. LanguageTool keeps a web address whole as one token, so an
 * address holding a bracket or a parenthesis, as an article address often does, hands that rule an
 * expression that does not compile, and the check of the whole sentence fails with it.
 *
 * <p>Every sentence is therefore handed to LanguageTool with each such character of a token longer
 * than one character replaced by an underscore. A token that long holding one is an address or a
 * path, never a word, so no rule reads it as wording. The replacement keeps every offset, and it
 * leaves alone a bracket or a question mark standing as a token of its own, which is punctuation the
 * rules read.
 *
 * @param text the sentence as it was handed to LanguageTool
 */
record LiteralTokens(String text) {

    private static final Pattern SYNTAX = Pattern.compile("[\\[\\](){}*+?|\\\\]");

    private static final char LITERAL = '_';

    /**
     * Gives the sentence with every syntax character of a whole token replaced.
     *
     * @param engine the engine whose tokenizer decides what one token is
     * @return the sentence, of the same length, as the engine reads it
     */
    String shown(JLanguageTool engine) {
        return this.shown(engine.getLanguage().getWordTokenizer().tokenize(this.text()));
    }

    /**
     * Gives the sentence with every syntax character of a whole token replaced, from its tokens.
     *
     * <p>Tokens that do not add up to the sentence give no offsets to keep, so the sentence is then
     * handed over as written.
     *
     * @param tokens the tokens the tokenizer split the sentence into, in order
     * @return the sentence, of the same length, as the engine reads it
     */
    String shown(List<String> tokens) {
        StringBuilder shown = new StringBuilder(this.text().length());
        tokens.forEach(
            token -> shown.append(
                token.length() > 1 ? SYNTAX.matcher(token).replaceAll(String.valueOf(LITERAL)) : token
            )
        );
        return shown.length() == this.text().length() ? shown.toString() : this.text();
    }
}

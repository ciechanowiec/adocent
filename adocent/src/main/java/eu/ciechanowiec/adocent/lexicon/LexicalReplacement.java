package eu.ciechanowiec.adocent.lexicon;

/**
 * An ordered expression and the wording it proposes.
 *
 * @param pattern     the expression to recognize
 * @param replacement the proposed wording or replacement expression
 */
public record LexicalReplacement(String pattern, String replacement) {
}

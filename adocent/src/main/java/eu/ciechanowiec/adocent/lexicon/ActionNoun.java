package eu.ciechanowiec.adocent.lexicon;

/**
 * An action noun and its complements in a supported construction.
 *
 * @param word        the action noun
 * @param article     the preceding article
 * @param preposition the following preposition
 * @param replacement the direct verb
 */
public record ActionNoun(String word, String article, String preposition, String replacement) {
}

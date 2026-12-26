package eu.ciechanowiec.adocent.lexicon;

/**
 * Two spelling families and their declared preference.
 *
 * @param first     the first spelling expression
 * @param second    the second spelling expression
 * @param preferred whether the second family has dialect precedence
 */
public record SpellingVariants(String first, String second, boolean preferred) {
}

package eu.ciechanowiec.adocent.rule.terminology;

/**
 * How one word of a term sits in its line: whether its position dictates its case, what joins it to
 * the previous word and what possessive marker follows it.
 *
 * @param neutral whether the position of the word dictates its case
 * @param joint   what joins the word to the previous word of the term, empty for the first word
 * @param marker  the possessive marker after the word, empty when there is none
 */
record TermSetting(boolean neutral, String joint, String marker) {
}

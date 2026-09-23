package eu.ciechanowiec.adocent.rule.wording;

/**
 * An explicit expansion and its acronym in one offset space.
 *
 * @param term   the exact acronym spelling, including a written plural suffix
 * @param first  the offset of the full wording
 * @param offset the offset of the acronym
 */
public record AcronymExpansion(String term, int first, int offset) {
}

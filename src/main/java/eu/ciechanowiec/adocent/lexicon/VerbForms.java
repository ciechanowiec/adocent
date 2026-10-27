package eu.ciechanowiec.adocent.lexicon;

/**
 * The four forms a supported English construction uses.
 *
 * @param base        the base form
 * @param present     the third-person present form
 * @param past        the past form
 * @param progressive the progressive form
 */
public record VerbForms(String base, String present, String past, String progressive) {
}

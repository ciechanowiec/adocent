package eu.ciechanowiec.adocent.wording;

/**
 * One prescribed word in a recognized locator, separate from its source names.
 *
 * @param term   the recognized wording
 * @param offset its character offset in the original locator
 */
public record LocatorToken(WrittenTerm term, int offset) {
}

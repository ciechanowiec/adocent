package eu.ciechanowiec.adocent.rule.source.locator;

/**
 * A locator that does not lead to the quote it stands beside.
 *
 * @param offset  the zero-based offset of the locator in the expanded source
 * @param length  how many characters the locator covers
 * @param message what is wrong with it
 */
public record LocatorFault(int offset, int length, Worded message) {
}

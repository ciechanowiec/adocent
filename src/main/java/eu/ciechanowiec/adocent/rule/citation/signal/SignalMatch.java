package eu.ciechanowiec.adocent.rule.citation.signal;

/**
 * One inference signal found in a stretch of text, and where it was found.
 *
 * <p>The name is what two stretches are compared by rather than the wording each of them writes, so
 * an inflected form in a claim and another inflected form of the same word in a quote count as the
 * one signal. A numeral names itself, because two different numbers are two different counts.
 *
 * @param name   the entry of the catalog the signal belongs to
 * @param offset the zero-based offset the signal was found at
 * @param length how many characters the signal covers
 */
public record SignalMatch(String name, int offset, int length) {
}

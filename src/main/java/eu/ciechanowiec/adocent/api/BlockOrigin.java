package eu.ciechanowiec.adocent.api;

/**
 * Assessed block ownership from a real native cursor, with a bounded drawing classification.
 *
 * @param position the one-based first content line in the expanded source
 * @param diagram  whether the intact native content establishes a supported drawing
 */
public record BlockOrigin(int position, boolean diagram) {
}

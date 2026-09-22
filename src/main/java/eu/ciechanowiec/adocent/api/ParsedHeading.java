package eu.ciechanowiec.adocent.api;

/**
 * A heading owned by the native document tree, before that tree leaves document assembly.
 *
 * @param position the one-based line in the expanded sources
 * @param rendered the native inline rendering of its title
 */
public record ParsedHeading(int position, String rendered) {
}

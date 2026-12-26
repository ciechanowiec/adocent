package eu.ciechanowiec.adocent.facts.parse;

/**
 * A standalone declaration attached to an eligible native table or figure occurrence.
 *
 * @param identifier the identifier the native block actually carries
 * @param position   the declaration's one-based expanded source position
 */
public record BlockAnchor(String identifier, int position) {
}

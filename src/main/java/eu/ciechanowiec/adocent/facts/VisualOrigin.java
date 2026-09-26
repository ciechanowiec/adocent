package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.api.SourceSpan;

/**
 * One assessed native visual occurrence and its positive figure-use evidence.
 *
 * @param position the one-based expanded source position
 * @param span     the original diagnostic position
 * @param figure   whether the supported syntax positively establishes informational figure use
 */
public record VisualOrigin(int position, SourceSpan span, boolean figure) {
}

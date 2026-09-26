package eu.ciechanowiec.adocent.facts;

import java.util.Optional;

/**
 * Caption and alternative-text facts from one native visual, without judging informational equivalence.
 *
 * @param origin  original occurrence and positive figure-use evidence
 * @param caption the attached title or a qualified enclosing example title
 * @param image   image-specific alternatives, absent for a recognised ASCII drawing
 */
public record NativeVisual(VisualOrigin origin, VisualCaption caption, Optional<ImageAlternative> image) {
}

package eu.ciechanowiec.adocent.facts.parse;

import java.util.Optional;

/**
 * Caption presence with independent assessment of conditional enclosing-title ownership.
 *
 * @param text     the positively attached or qualified caption
 * @param assessed whether absence can be judged without unresolved explanatory ownership
 */
public record VisualCaption(Optional<String> text, boolean assessed) {
}

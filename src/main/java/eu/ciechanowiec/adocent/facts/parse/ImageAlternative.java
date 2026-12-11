package eu.ciechanowiec.adocent.facts.parse;

import java.util.Optional;

/**
 * Authored image alternative text and independent contextual facts from the native parse.
 *
 * @param alt             the resolved authored alt, excluding a synthesized filename default
 * @param associatedProse whether explicitly associated prose makes route selection unassessed
 * @param decorative      whether the author explicitly identifies decorative use
 * @param assessed        whether authored-alt provenance is known within the supported syntax
 */
public record ImageAlternative(Optional<String> alt, boolean associatedProse, boolean decorative, boolean assessed) {
}

package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import java.util.Optional;

/**
 * A resolved target's structural kind and explicit declaration status.
 *
 * @param identifier the resolved native identifier
 * @param heading    the native section target, absent for other target kinds
 * @param explicit   whether an author declared the identifier
 * @param local      whether the target belongs to the already parsed input and its includes
 * @param label      the declared reference label, when present
 */
record ReferenceTarget(
    String identifier, Optional<ParsedHeading> heading, boolean explicit, boolean local, Optional<String> label
) {
}

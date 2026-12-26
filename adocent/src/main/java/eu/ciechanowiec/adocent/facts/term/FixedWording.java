package eu.ciechanowiec.adocent.facts.term;

import eu.ciechanowiec.airness.Justification;

/**
 * A fixed wording identity, shared across its domain groups.
 *
 * <p>The finding messages extend it from a package of their own, so it is not closed. The wording
 * catalog still names every identity: the fixed terms the catalog must define list each group.
 */
@SuppressWarnings({"PMD.ImplicitFunctionalInterface", "InterfaceMayBeAnnotatedFunctional"})
@Justification(
    "An identity the wording catalog names, implemented by enum constants and never by a lambda. It was sealed until "
        + "the finding messages moved to a package of their own, which a sealed type cannot reach"
)
public non-sealed interface FixedWording extends DocumentTerm {

}

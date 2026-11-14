package eu.ciechanowiec.adocent.facts;

/**
 * The closed set of fixed wording identities, shared across their domain groups.
 */
public sealed interface FixedWording extends DocumentTerm permits MarkerWording, LocatorWord, RenderLabel,
    LegalProseWording, FindingWording {

}

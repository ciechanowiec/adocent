package eu.ciechanowiec.adocent.facts.term;

/**
 * One concept whose prescribed wording the document language selects.
 */
public sealed interface DocumentTerm permits SourceFieldName, SourceType, FixedWording, LegalValue {

    /**
     * Gives the stable identifier in the wording catalog.
     *
     * @return the language-independent identifier
     */
    String id();
}

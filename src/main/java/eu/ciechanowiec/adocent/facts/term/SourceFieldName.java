package eu.ciechanowiec.adocent.facts.term;

/**
 * The closed set of source field name identities, shared across their domain groups.
 */
public sealed interface SourceFieldName extends DocumentTerm permits CommonField, AccessField, CorrespondenceField,
    PublicationField, DocumentField, TechnicalField, LegalField {

}

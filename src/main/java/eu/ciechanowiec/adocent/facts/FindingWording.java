package eu.ciechanowiec.adocent.facts;

/**
 * The closed set of finding message identities, one group per rule group that words its findings.
 *
 * <p>A message is worded in the wording catalog in both languages, with the same placeholders in
 * each, so a rule names the identity and fills the wording of the language it checks.
 */
public sealed interface FindingWording extends FixedWording permits CitationBibliographyMessage, CitationEntryMessage,
    CitationMessage, CommonMessage, ConventionDateMessage, ConventionMessage, ConventionNumberMessage,
    DiagramDrawioMessage, DiagramDrawioReasonMessage, DiagramMessage, LanguageToolMessage, MarkupAnchorMessage,
    MarkupBlockMessage, MarkupCharacterMessage, MarkupCodeMessage, MarkupMessage, MarkupSpaceMessage,
    MarkupSyntaxMessage, MarkupTextMessage, PolishActMessage, PolishMessage, PolishReferenceMessage, ProseMessage,
    ProseSentenceMessage, ReadabilityMessage, StructureHeadingMessage, StructureListMessage, StructureMessage,
    StructureProseMessage, TerminologyMessage {

}

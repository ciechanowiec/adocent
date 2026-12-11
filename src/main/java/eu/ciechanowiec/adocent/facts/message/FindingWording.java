package eu.ciechanowiec.adocent.facts.message;

import eu.ciechanowiec.adocent.facts.term.FixedWording;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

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
    ProseSentenceMessage, ReadabilityMessage, SourceActMessage, SourceCatalogMessage, SourceLegalShapeMessage,
    SourceLocatorMessage, SourceMailMessage, SourceMessage, SourceSchemaMessage, StructureHeadingMessage,
    StructureListMessage, StructureMessage, StructureProseMessage, TerminologyMessage {

    /**
     * Gives every finding message identity, group by group.
     *
     * @return the identities of all the groups
     */
    static List<FindingWording> all() {
        return Stream.<FindingWording[]>of(
            CitationBibliographyMessage.values(), CitationEntryMessage.values(), CitationMessage.values(),
            CommonMessage.values(), ConventionDateMessage.values(), ConventionMessage.values(),
            ConventionNumberMessage.values(), DiagramDrawioMessage.values(), DiagramDrawioReasonMessage.values(),
            DiagramMessage.values(), LanguageToolMessage.values(), MarkupAnchorMessage.values(),
            MarkupBlockMessage.values(), MarkupCharacterMessage.values(), MarkupCodeMessage.values(),
            MarkupMessage.values(), MarkupSpaceMessage.values(), MarkupSyntaxMessage.values(),
            MarkupTextMessage.values(), PolishActMessage.values(), PolishMessage.values(),
            PolishReferenceMessage.values(), ProseMessage.values(), ProseSentenceMessage.values(),
            ReadabilityMessage.values(), SourceActMessage.values(), SourceCatalogMessage.values(),
            SourceLegalShapeMessage.values(), SourceLocatorMessage.values(), SourceMailMessage.values(),
            SourceMessage.values(), SourceSchemaMessage.values(), StructureHeadingMessage.values(),
            StructureListMessage.values(), StructureMessage.values(), StructureProseMessage.values(),
            TerminologyMessage.values()
        ).flatMap(Arrays::stream).toList();
    }
}

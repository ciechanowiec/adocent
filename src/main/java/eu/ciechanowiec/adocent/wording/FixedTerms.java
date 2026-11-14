package eu.ciechanowiec.adocent.wording;

import eu.ciechanowiec.adocent.facts.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.CitationEntryMessage;
import eu.ciechanowiec.adocent.facts.CitationMessage;
import eu.ciechanowiec.adocent.facts.CommonMessage;
import eu.ciechanowiec.adocent.facts.ConventionDateMessage;
import eu.ciechanowiec.adocent.facts.ConventionMessage;
import eu.ciechanowiec.adocent.facts.ConventionNumberMessage;
import eu.ciechanowiec.adocent.facts.DiagramDrawioMessage;
import eu.ciechanowiec.adocent.facts.DiagramDrawioReasonMessage;
import eu.ciechanowiec.adocent.facts.DiagramMessage;
import eu.ciechanowiec.adocent.facts.FixedWording;
import eu.ciechanowiec.adocent.facts.LanguageToolMessage;
import eu.ciechanowiec.adocent.facts.LegalProseWording;
import eu.ciechanowiec.adocent.facts.LocatorWord;
import eu.ciechanowiec.adocent.facts.MarkerWording;
import eu.ciechanowiec.adocent.facts.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.facts.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.MarkupMessage;
import eu.ciechanowiec.adocent.facts.MarkupSpaceMessage;
import eu.ciechanowiec.adocent.facts.MarkupSyntaxMessage;
import eu.ciechanowiec.adocent.facts.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.PolishActMessage;
import eu.ciechanowiec.adocent.facts.PolishMessage;
import eu.ciechanowiec.adocent.facts.PolishReferenceMessage;
import eu.ciechanowiec.adocent.facts.ProseMessage;
import eu.ciechanowiec.adocent.facts.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.ReadabilityMessage;
import eu.ciechanowiec.adocent.facts.RenderLabel;
import eu.ciechanowiec.adocent.facts.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.StructureListMessage;
import eu.ciechanowiec.adocent.facts.StructureMessage;
import eu.ciechanowiec.adocent.facts.StructureProseMessage;
import eu.ciechanowiec.adocent.facts.TerminologyMessage;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The fixed labels, markers and keywords the wording catalog must define.
 */
@UtilityClass
final class FixedTerms {

    static List<FixedWording> all() {
        return Stream.<FixedWording[]>of(
            MarkerWording.values(), LocatorWord.values(), RenderLabel.values(), LegalProseWording.values(),
            CitationBibliographyMessage.values(), CitationEntryMessage.values(), CitationMessage.values(),
            CommonMessage.values(), ConventionDateMessage.values(), ConventionMessage.values(),
            ConventionNumberMessage.values(), DiagramDrawioMessage.values(), DiagramDrawioReasonMessage.values(),
            DiagramMessage.values(), LanguageToolMessage.values(), MarkupAnchorMessage.values(),
            MarkupBlockMessage.values(), MarkupCharacterMessage.values(), MarkupCodeMessage.values(),
            MarkupMessage.values(), MarkupSpaceMessage.values(), MarkupSyntaxMessage.values(),
            MarkupTextMessage.values(), PolishActMessage.values(), PolishMessage.values(),
            PolishReferenceMessage.values(), ProseMessage.values(), ProseSentenceMessage.values(),
            ReadabilityMessage.values(), StructureHeadingMessage.values(), StructureListMessage.values(),
            StructureMessage.values(), StructureProseMessage.values(), TerminologyMessage.values()
        ).flatMap(Arrays::stream).toList();
    }
}

package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Warns about a quote absent from the text recognized in a picture or in rendered pages.
 *
 * <p>Recognizing the text in a picture drops and confuses characters that a reader of the picture
 * sees perfectly well, and the rendered pages of a document without a text layer are pictures, so a
 * quote missing from what was recognized is a reading worth checking rather than proof that the
 * source lacks the wording. The author is told to look at the source, and the run is not stopped.
 *
 * @param evidence the quotes of a document searched for in their sources, gathered once each
 */
record QuoteOcr(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteOcr");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence()
            .quotes(parsed)
            .stream()
            .filter(check -> check.outcome() == QuoteOutcome.UNRECOGNIZED)
            .map(
                check -> check.found(
                    WordingCatalog.carried()
                        .formatted(SourceMessage.QUOTE_OCR, parsed.document().language(), check.path())
                )
            ).toList();
    }
}

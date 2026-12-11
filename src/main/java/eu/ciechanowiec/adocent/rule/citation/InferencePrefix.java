package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.signal.ClaimSignals;
import eu.ciechanowiec.adocent.rule.citation.signal.SignalMatch;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a claim that states what none of its sources states without saying so.
 *
 * <p>A count, a universal, an aggregate or a superlative that no cited quote carries is content the
 * author put together rather than content a source reported. The claim may well be right, and the
 * rule does not dispute it. What the rule asks is that the claim declare what it is, by opening its
 * footnote with the inference prefix, so that the reader reads the citation as premises rather than
 * as proof.
 *
 * <p>Only the first signal of a claim is reported. One claim that overreaches is one defect, and a
 * sentence carrying four numbers would otherwise be reported four times for the one prefix it is
 * missing.
 */
record InferencePrefix() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return CitationReading.rule("InferencePrefix");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        ClaimSignals signals = ClaimSignals.inference(document.language());
        return new ClaimScope(new CitationReading(parsed), signals)
            .unsupported()
            .stream()
            .map(claim -> finding(claim, document.language()))
            .toList();
    }

    private static Finding finding(UnsupportedClaim claim, Language language) {
        SignalMatch signal = claim.missing().getFirst();
        ClaimSegment segment = claim.segment();
        CitedFootnote footnote = segment.lead();
        String written = segment.claim().substring(signal.offset(), signal.offset() + signal.length());
        return footnote.found(
            WordingCatalog.carried().formatted(
                CitationMessage.INFERENCE, language, written, WordingCatalog.carried().text(
                    MarkerWording.INFERENCE, language
                )
            ),
            segment.claimStart() + signal.offset(),
            signal.length()
        );
    }
}

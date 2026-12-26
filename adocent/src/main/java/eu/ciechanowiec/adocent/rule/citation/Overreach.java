package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.signal.ClaimSignals;
import eu.ciechanowiec.adocent.rule.citation.signal.SignalMatch;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Warns where a claim reaches further than the wording its sources carry.
 *
 * <p>A quote of one item cannot support a claim about the whole set. Where a claim states a
 * universal, an aggregate or a superlative that none of its quotes states, the claim has either
 * summarized the source correctly or overstated it, and only the author can tell which, so the
 * finding is a warning that leaves the run successful.
 *
 * <p>The rule reads the same comparison as the rule on the inference prefix and reports differently.
 * It names possible unsupported scope rather than a missing classification, so it reads only the
 * words of the catalog and leaves numerals to that rule, and it reports every word of the claim its
 * quotes do not carry rather than stopping at the first, because each of them is scope of its own.
 */
record Overreach() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return CitationReading.rule("Overreach");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        Language language = document.language();
        ClaimSignals signals = ClaimSignals.overreach(language);
        return new ClaimScope(new CitationReading(parsed), signals)
            .unsupported()
            .stream()
            .flatMap(claim -> claim.missing().stream().map(signal -> finding(claim.segment(), signal, language)))
            .toList();
    }

    private static Finding finding(ClaimSegment segment, SignalMatch signal, Language language) {
        String written = segment.claim().substring(signal.offset(), signal.offset() + signal.length());
        return segment.lead().found(
            WordingCatalog.carried().formatted(CitationMessage.OVERREACH, language, written),
            segment.claimStart() + signal.offset(),
            signal.length()
        );
    }
}

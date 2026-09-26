package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
        ClaimSignals signals = ClaimSignals.overreach(document.language());
        return new ClaimScope(new CitationReading(parsed), signals)
            .unsupported()
            .stream()
            .flatMap(claim -> claim.missing().stream().map(signal -> finding(claim.segment(), signal)))
            .toList();
    }

    private static Finding finding(ClaimSegment segment, SignalMatch signal) {
        String written = segment.claim().substring(signal.offset(), signal.offset() + signal.length());
        return segment.lead().found(
            "The claim states \"%s\", which none of the quotes it cites carries, so the claim may reach "
                .formatted(written) + "past what its sources support",
            segment.claimStart() + signal.offset(),
            signal.length()
        );
    }
}

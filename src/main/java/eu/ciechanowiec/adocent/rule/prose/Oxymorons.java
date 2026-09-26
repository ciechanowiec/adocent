package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a pairing whose two halves contradict.
 *
 * <p>When the two halves of a phrase cancel, the phrase names no state at all and the reader has to
 * decide which half to believe. One of the two is the claim, and it is the one that belongs in the
 * sentence.
 */
record Oxymorons() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("oxymorons"),
        "'%s' pairs two halves that contradict"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Oxymorons");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

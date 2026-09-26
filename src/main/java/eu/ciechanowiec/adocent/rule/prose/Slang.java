package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects an internet abbreviation standing in for the phrase.
 *
 * <p>An abbreviation of this kind is read by the readers who already know it and skipped by the ones
 * who do not, so it splits the audience for no gain. Written out it costs a few characters and
 * reaches everyone.
 */
record Slang() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("slang"),
        "Internet abbreviation '%s' where the phrase is due"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Slang");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

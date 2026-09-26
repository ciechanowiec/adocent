package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a phrase a shorter equivalent of the same meaning replaces.
 *
 * <p>A long phrase and its short equivalent make the same claim, so the length is paid for nothing.
 * Every word a reader passes over is a word they had to read first.
 */
record TooWordy() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("too-wordy"),
        "Wordy phrase '%s', which a shorter equivalent states"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("TooWordy");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a worn phrase carrying no information of its own.
 *
 * <p>A cliche is read as a unit rather than as words, so a reader takes nothing from it beyond the
 * fact that it was written. Whatever it was standing in for is the sentence that belongs there.
 */
record Cliches() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("cliches"),
        "Cliche '%s' carries no information of its own"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Cliches");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

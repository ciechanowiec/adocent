package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Rejects a phrase whose words do not carry the intended sense.
 *
 * <p>A malapropism reaches for a word that sounds like the intended one and lands on a different
 * meaning, so the sentence says something its author did not. The reader is left to guess which of
 * the two readings was meant.
 */
record Malapropisms() implements BuiltInCheck {

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.words("malapropisms"),
        "'%s' does not carry the sense the sentence needs"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Malapropisms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

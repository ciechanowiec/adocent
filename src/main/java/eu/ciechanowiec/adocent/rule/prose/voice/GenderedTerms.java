package eu.ciechanowiec.adocent.rule.prose.voice;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.SwapSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;

/**
 * Rejects an occupation or role term carrying a gender the role does not have.
 *
 * <p>A role term that names a gender says something about the role that is not true of it, and a
 * reader who does not match the term has been told the role is not theirs. The neutral term
 * describes the same work.
 */
record GenderedTerms() implements BuiltInCheck {

    private static final SwapSweep SWEEP = SwapSweep.of(
        "gendered-terms",
        "'%s' carries a gender the role does not have, where '%s' does not"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("GenderedTerms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}

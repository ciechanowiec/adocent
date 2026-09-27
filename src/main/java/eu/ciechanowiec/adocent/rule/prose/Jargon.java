package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import java.util.List;

/**
 * Rejects an office idiom standing in for a plain statement.
 *
 * <p>An office idiom names a maneuver rather than a fact, so two readers can take two different
 * things from it. The plain statement it replaces is the one both of them read the same way.
 */
record Jargon() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("jargon", language)),
            "Office idiom '%s' where a plain statement is due"
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Jargon");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

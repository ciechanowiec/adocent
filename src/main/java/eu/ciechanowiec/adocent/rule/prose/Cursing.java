package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import java.util.List;

/**
 * Rejects profanity.
 *
 * <p>Profanity reports how the author felt rather than what the system did, and a reader who came for
 * the second has to step over the first. The technical word is the one that can be acted on.
 */
record Cursing() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("cursing", language)),
            "Profanity '%s' where the technical word is due"
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Cursing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects an internet abbreviation standing in for the phrase.
 *
 * <p>An abbreviation of this kind is read by the readers who already know it and skipped by the ones
 * who do not, so it splits the audience for no gain. Written out it costs a few characters and
 * reaches everyone.
 */
public record Slang() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("slang", language)),
            WordingCatalog.carried().text(ProseMessage.SLANG, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Slang");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

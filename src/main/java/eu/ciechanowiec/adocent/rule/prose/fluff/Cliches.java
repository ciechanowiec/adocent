package eu.ciechanowiec.adocent.rule.prose.fluff;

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
 * Rejects a worn phrase carrying no information of its own.
 *
 * <p>A cliche is read as a unit rather than as words, so a reader takes nothing from it beyond the
 * fact that it was written. Whatever it was standing in for is the sentence that belongs there.
 */
public record Cliches() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("cliches", language)),
            WordingCatalog.carried().text(ProseMessage.CLICHE, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Cliches");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

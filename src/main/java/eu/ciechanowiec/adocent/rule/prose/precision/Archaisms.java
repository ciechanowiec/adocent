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
 * Rejects a word no practitioner would say aloud today.
 *
 * <p>An archaism dates the document rather than the claim, and a reader who has to translate it has
 * stopped reading the sentence. The word a practitioner would use in conversation is the one they
 * read fastest.
 */
public record Archaisms() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("archaisms", language)),
            WordingCatalog.carried().text(ProseMessage.ARCHAISM, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Archaisms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

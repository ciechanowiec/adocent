package eu.ciechanowiec.adocent.rule.prose.voice;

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
 * Rejects a term that demeans a group.
 *
 * <p>A term of this kind tells part of the audience that the document was not written for them, and
 * no technical point ever needs it. Nothing is lost by removing it because it was carrying nothing
 * technical in the first place.
 */
public record OffensiveTerms() implements BuiltInCheck {

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            ProseCorpus.words(ProseCorpus.of("offensive-terms", language)),
            WordingCatalog.carried().text(ProseMessage.OFFENSIVE, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("OffensiveTerms");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

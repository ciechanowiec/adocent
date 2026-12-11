package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.SwapSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a longer variant where a shorter standard form exists.
 *
 * <p>Two spellings of one word make a reader wonder whether two things were meant. Settling on the
 * shorter standard form removes the question and shortens the sentence at the same time.
 *
 * <p>A quotation in the author's own words is read too, since the author chose its words. A
 * quotation a cited source holds exactly is not.
 */
public record Needless() implements BuiltInCheck {

    private static final Bilingual<SwapSweep> SWEEP = Bilingual.of(
        language -> SwapSweep.of(
            ProseCorpus.of("needless", language),
            WordingCatalog.carried().text(ProseMessage.LONGER_VARIANT, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Needless");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).foundWithQuotations(parsed);
    }
}

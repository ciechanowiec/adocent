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
 * Rejects a form that is not standard in the language of the document.
 *
 * <p>A form outside the standard costs the reader a stop to work out what was meant, and it puts the
 * whole sentence in doubt while they do. The standard form is the same length and carries the same
 * meaning.
 */
public record Nonwords() implements BuiltInCheck {

    private static final Bilingual<SwapSweep> SWEEP = Bilingual.of(
        language -> SwapSweep.of(
            ProseCorpus.of("nonwords", language),
            WordingCatalog.carried().text(ProseMessage.NONWORD, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Nonwords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

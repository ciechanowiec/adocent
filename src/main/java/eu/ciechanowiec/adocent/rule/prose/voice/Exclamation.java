package eu.ciechanowiec.adocent.rule.prose.voice;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects an exclamation point in body text.
 *
 * <p>An exclamation point asks the reader to supply an emphasis the sentence did not earn, and the
 * sentence reads exactly the same without it. A statement worth stressing is stressed by where it
 * stands, not by its punctuation.
 */
public record Exclamation() implements BuiltInCheck {

    private static final String SHOUT
        = "[\\p{L}\\p{N}_]+!(?=\\s|$)";

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            Pattern.compile(SHOUT), WordingCatalog.carried().text(ProseSentenceMessage.EXCLAMATION, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Exclamation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

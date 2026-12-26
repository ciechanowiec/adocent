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
 * Rejects repeated terminal punctuation used for emphasis.
 *
 * <p>Repeating a question mark or an exclamation point raises the volume of a sentence without
 * changing what it says. A sentence that needs the volume is a sentence whose wording has not been
 * settled.
 */
public record Hyperbole() implements BuiltInCheck {

    private static final String SHOUTED
        = "\\p{L}+[!?]{2,}";

    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            Pattern.compile(SHOUTED), WordingCatalog.carried().text(ProseSentenceMessage.REPEATED_PUNCTUATION, language)
        )
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Hyperbole");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a sentence running more words than the configured cap.
 *
 * <p>The ported {@code sentence-length} blanked an italic span out before counting, on the reading
 * that a term written in italics is a term the sentence names rather than one it uses. The
 * specification fixes the contexts a rule about wording leaves out, and italics are not among them,
 * so a word a sentence emphasises is counted here as the word it is.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record SentenceLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("SentenceLength");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new EachSentence(this.configuration(), this.id())
            .measured(document, SentenceLength::finding);
    }

    private static Optional<Finding> finding(DocumentElement sentence, String wording, int cap) {
        long words = new ProseWords(wording).count();
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    sentence,
                    ("Sentence runs %d words, exceeding the cap of %d; split it so that one "
                        + "sentence carries one thought").formatted(counted, cap)
                )
            );
    }
}

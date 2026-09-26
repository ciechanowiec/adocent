package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a sentence running more words than the configured cap.
 *
 * <p>An italic span is counted rather than blanked out. A term written in italics could be read as a
 * term the sentence names rather than one it uses, but the specification fixes the contexts a rule
 * about wording leaves out and italics are not among them, so a word a sentence emphasises is
 * counted as the word it is.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record SentenceLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("SentenceLength");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new EachSentence(this.configuration(), this.id())
            .measured(parsed, SentenceLength::finding);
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

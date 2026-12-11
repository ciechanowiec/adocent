package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
        Language language = parsed.document().language();
        return new EachSentence(this.configuration(), this.id())
            .measured(parsed, (sentence, wording, cap) -> finding(sentence, wording, cap, language));
    }

    private static Optional<Finding> finding(DocumentElement sentence, String wording, int cap, Language language) {
        long words = new ProseWords(wording).count();
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    sentence,
                    WordingCatalog.carried().formatted(ReadabilityMessage.LONG_SENTENCE, language, counted, cap)
                )
            );
    }
}

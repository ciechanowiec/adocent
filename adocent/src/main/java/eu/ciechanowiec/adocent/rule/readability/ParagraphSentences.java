package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a paragraph holding more sentences than the configured cap.
 *
 * <p>A paragraph is an element of the model here, and its sentences are the sentences the parse
 * found, so the rule measures the paragraph a reader meets rather than the sentence endings an
 * author happened to write on one line.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record ParagraphSentences(EffectiveConfiguration configuration) implements DocumentCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("ParagraphSentences");
    }

    @Override
    public List<Finding> findings(Document document) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        return document.body()
            .paragraphs()
            .stream()
            .map(paragraph -> finding(paragraph, cap, document.language()))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Paragraph paragraph, int cap, Language language) {
        return Optional.of(paragraph.sentences().size())
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    paragraph,
                    WordingCatalog.carried().formatted(ReadabilityMessage.MANY_SENTENCES, language, counted, cap)
                )
            );
    }
}

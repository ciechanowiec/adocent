package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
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
            .map(paragraph -> finding(paragraph, cap))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Paragraph paragraph, int cap) {
        return Optional.of(paragraph.sentences().size())
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    paragraph,
                    ("Paragraph holds %d sentences, exceeding the cap of %d; split it so that one "
                        + "paragraph carries one topic").formatted(counted, cap)
                )
            );
    }
}

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a paragraph holding more sentences than the configured cap.
 *
 * <p>The ported {@code one-paragraph-one-topic} counted the sentence endings written on one source
 * line, because the style it belonged to had no reading of a document beyond its lines. A paragraph
 * is an element of the model here, and its sentences are the sentences the parse found, so the rule
 * measures the paragraph a reader meets rather than the line an author typed.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record ParagraphSentences(EffectiveConfiguration configuration) implements BuiltInCheck {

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

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Every sentence of one document, measured one by one against the cap of one rule.
 *
 * <p>The cap is read from the effective configuration once for the whole document, and the wording
 * of the document is masked once as well, because both are the same for every sentence and reading
 * either of them again for each sentence would only be slower.
 *
 * @param configuration the effective configuration the cap is read from
 * @param rule          the rule the cap belongs to
 */
record EachSentence(EffectiveConfiguration configuration, RuleId rule) {

    /**
     * Measures every sentence of one document.
     *
     * @param parsed  the document to walk
     * @param measure what to measure each sentence by
     * @return the findings the measurement raised, in the order the sentences are written
     */
    List<Finding> measured(ParsedDocument parsed, SentenceMeasure measure) {
        Document document = parsed.document();
        int cap = new ConfiguredSetting(this.configuration(), this.rule()).value();
        WordedSpan wording = WordedSpan.of(parsed);
        return document.body().paragraphs().stream()
            .flatMap(paragraph -> measured(paragraph, wording.within(paragraph.location()), measure, cap))
            .toList();
    }

    private static Stream<Finding> measured(
        Paragraph paragraph, WordedSpan wording, SentenceMeasure measure, int cap
    ) {
        return paragraph.sentences().stream()
            .map(sentence -> measure.of(sentence, wording.wording(sentence.span()), cap))
            .flatMap(Optional::stream);
    }
}

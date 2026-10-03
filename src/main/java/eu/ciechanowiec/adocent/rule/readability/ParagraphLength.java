package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a document whose paragraphs run longer on average than the configured cap.
 *
 * <p>The measurement is of the document rather than of any one paragraph, so the finding is raised
 * against the document. A document may carry one long paragraph among many short ones without a
 * reader ever losing the thread, which is why the mean is measured rather than every paragraph, and
 * why the sentence and paragraph rules of this group are the ones that object to a single overlong
 * stretch of prose.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record ParagraphLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("ParagraphLength");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        List<Paragraph> paragraphs = document.body().paragraphs();
        WordedSpan wording = WordedSpan.of(parsed);
        return Optional.of(paragraphs)
            .filter(written -> !written.isEmpty())
            .map(written -> new RoundedMean(mean(written, wording)))
            .filter(mean -> mean.above(cap))
            .map(mean -> said(document, mean, paragraphs.size(), cap))
            .stream()
            .toList();
    }

    private static double mean(Collection<Paragraph> paragraphs, WordedSpan wording) {
        long words = paragraphs.stream()
            .mapToLong(
                paragraph -> new ProseWords(wording.within(paragraph.location()).wording(paragraph.span())).count()
            )
            .sum();
        return (double) words / paragraphs.size();
    }

    private static Finding said(DocumentElement document, RoundedMean mean, int written, int cap) {
        return Finding.at(
            document,
            ("The document averages %s words over its %d paragraphs, exceeding the cap of %d; "
                + "break the longer ones up").formatted(mean.written(), written, cap)
        );
    }
}

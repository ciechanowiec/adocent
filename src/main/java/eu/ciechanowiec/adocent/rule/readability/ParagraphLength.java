package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a document whose paragraphs run longer on average than the configured cap.
 *
 * <p>A document may carry one long paragraph among many short ones without a reader ever losing the
 * thread, which is why the mean is measured rather than every paragraph, and why the sentence and
 * paragraph rules of this group are the ones that object to a single overlong stretch of prose. The
 * measurement is of the document, but the finding is raised against the longest paragraphs, as many
 * as {@link HeaviestParagraphs} needs to bring the mean of the rest within the cap, so that the
 * writer is told which passages to break up.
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
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        List<Paragraph> paragraphs = parsed.document().body().paragraphs();
        WordedSpan wording = WordedSpan.of(parsed);
        List<WordTally> tallies = paragraphs.stream()
            .map(
                paragraph -> new WordTally(
                    new ProseWords(wording.within(paragraph.location()).wording(paragraph.span())).count(), 1
                )
            ).toList();
        HeaviestParagraphs<WordTally> longest = new HeaviestParagraphs<>(paragraphs, tallies);
        WordTally whole = WordTally.sum(tallies);
        return Optional.of(new RoundedMean(whole.value()))
            .filter(mean -> mean.above(cap))
            .map(mean -> said(longest.above(whole, cap), mean, paragraphs.size(), cap))
            .orElse(List.of());
    }

    private static List<Finding> said(List<Paragraph> longest, RoundedMean mean, int written, int cap) {
        String message = ("The document averages %s words over its %d paragraphs, exceeding the cap of %d; "
            + "this paragraph is among the longest, so break it up").formatted(mean.written(), written, cap);
        return longest.stream().map(paragraph -> Finding.at(paragraph, message)).toList();
    }
}

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
 * writer is told which passages to break up. Each finding gives the length of its own paragraph,
 * which runs above the cap, because the mean of the rest would otherwise already be within it.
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
        List<Paragraph> heaviest = Optional.of(new RoundedMean(whole.value()))
            .filter(mean -> mean.above(cap))
            .map(_ -> longest.above(whole, cap))
            .orElse(List.of());
        Language language = parsed.document().language();
        return heaviest.stream()
            .map(paragraph -> said(paragraph, tallies.get(paragraphs.indexOf(paragraph)), cap, language))
            .toList();
    }

    private static Finding said(Paragraph paragraph, WordTally words, int cap, Language language) {
        return Finding.at(
            paragraph,
            WordingCatalog.carried().formatted(ReadabilityMessage.LONG_PARAGRAPH, language, words.words(), cap)
        );
    }
}

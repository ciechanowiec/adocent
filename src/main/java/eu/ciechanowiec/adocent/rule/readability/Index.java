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
 * Rejects a document whose readability index stands above the configured cap.
 *
 * <p>A sentence that runs on and a word that runs on are the two things a reader carries at once, so
 * a document may trade one against the other and still read easily, and the cap is the cap of the
 * sum rather than of either. {@link ProseMeasure} states how the index is taken.
 *
 * <p>The measurement is of the document, but the finding is raised against the paragraphs that hold
 * the index above the cap, which {@link HeaviestParagraphs} selects, so that the writer is told which
 * passages to change. The cap differs by language because the same figure means different reading in
 * the two: Polish writes longer words for the same wording, and the built-in cap for Polish allows
 * for that.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record Index(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("Index");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        return Optional.of(ProseMeasure.of(parsed))
            .filter(ProseMeasure::measured)
            .filter(measure -> measure.above(cap))
            .map(measure -> said(parsed, measure, cap))
            .orElse(List.of());
    }

    private static List<Finding> said(ParsedDocument parsed, ProseMeasure measure, int cap) {
        List<Paragraph> paragraphs = parsed.document().body().paragraphs();
        WordedSpan wording = WordedSpan.of(parsed);
        List<ProseTally> tallies = paragraphs.stream()
            .map(paragraph -> ProseTally.of(paragraph, wording.within(paragraph.location())))
            .toList();
        Language language = parsed.document().language();
        String message = WordingCatalog.carried().formatted(
            ReadabilityMessage.INDEX, language, measure.written(language), cap
        );
        return new HeaviestParagraphs<>(paragraphs, tallies).above(ProseTally.sum(tallies), cap).stream()
            .map(paragraph -> Finding.at(paragraph, message))
            .toList();
    }
}

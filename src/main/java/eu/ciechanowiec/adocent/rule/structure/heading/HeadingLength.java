package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructuralWords;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.wording.HeadingLabel;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a heading holding more words than the configured cap.
 *
 * <p>Only the wording of the heading is counted. A cross-reference, a monospaced span or an anchor
 * written into a heading contributes markup rather than words a reader reads, so the count is taken
 * from the author-written wording view and the finding is reported where that view puts the wording.
 * A typed label such as {@code 2.1.} is reported by the heading-number rule and is not counted.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
public record HeadingLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("HeadingLength");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        Language language = parsed.document().language();
        return new StructureReading(parsed).actualHeadings().stream()
            .map(heading -> finding(heading, cap, language))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Heading heading, int cap, Language language) {
        String wording = heading.wording();
        int title = HeadingLabel.of(wording).map(HeadingLabel::end).orElse(0);
        long words = new StructuralWords(wording.substring(title)).count();
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> new Finding(
                    heading.line().span(heading.column(), heading.endColumn()),
                    WordingCatalog.carried().formatted(StructureHeadingMessage.LONG_HEADING, language, counted, cap),
                    Optional.empty()
                )
            );
    }
}

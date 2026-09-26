package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Rejects a heading holding more words than the configured cap.
 *
 * <p>Only the wording of the heading is counted. A cross-reference, a monospaced span or an anchor
 * written into a heading contributes markup rather than words a reader reads, so the count is taken
 * from the author-written wording view and the finding is reported where that view puts the wording.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record HeadingLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    @Override
    public RuleId id() {
        return StructureReading.rule("HeadingLength");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        return new StructureReading(parsed).actualHeadings().stream()
            .map(heading -> finding(heading, cap))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Heading heading, int cap) {
        long words = WORD.matcher(heading.wording()).results().count();
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> new Finding(
                    heading.line().span(heading.column(), heading.endColumn()),
                    "Heading holds %d words, exceeding the cap of %d".formatted(counted, cap),
                    Optional.empty()
                )
            );
    }
}

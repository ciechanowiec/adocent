package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a heading nested deeper than the configured number of levels.
 *
 * <p>A top-level section is written with two equals signs and counts as the first level, so a
 * heading written with as many equals signs as the cap allows plus one is one level too deep. The
 * document title is written with one equals sign and stands above the count.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record SectionNesting(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("SectionNesting");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        return new StructureReading(parsed).sections().stream()
            .filter(heading -> heading.level() - 1 > cap)
            .map(heading -> finding(heading, cap, parsed.document().language()))
            .toList();
    }

    private static Finding finding(Heading heading, int cap, Language language) {
        return Finding.at(
            heading.line().written(),
            WordingCatalog.carried().formatted(StructureHeadingMessage.DEEP_HEADING, language, heading.level() - 1, cap)
        );
    }
}

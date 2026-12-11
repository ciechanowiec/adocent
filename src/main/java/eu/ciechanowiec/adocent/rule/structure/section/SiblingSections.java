package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a section holding more subsections than the configured cap.
 *
 * <p>Subsections that outnumber what a reader can scan as one group mean that the outline lacks the
 * intermediate topics that would group them. The sections a table of contents lists first are the
 * chapters of the document rather than subsections of anything, so they are not counted: the
 * top-level sections of an article, the chapters of a book without parts, and the parts of a book.
 * The chapters of one part are subsections of that part and are counted. The section tree is the one
 * the document renders, so a section an include directive shifts under another counts there, a
 * special section such as a glossary or a bibliography counts like any other, and a discrete heading
 * opens no section and is not counted. The finding is reported once, at the heading of the section
 * holding the subsections.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record SiblingSections(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("SiblingSections");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        Language language = parsed.document().language();
        return parsed.document().sections().stream()
            .filter(section -> section.subsections().size() > cap)
            .map(section -> finding(section, cap, language))
            .toList();
    }

    private static Finding finding(Section section, int cap, Language language) {
        return Finding.at(
            section, WordingCatalog.carried().formatted(
                StructureHeadingMessage.MANY_SUBSECTIONS, language, section.subsections().size(), cap
            )
        );
    }
}

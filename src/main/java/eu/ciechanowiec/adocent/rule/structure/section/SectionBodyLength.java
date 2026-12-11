package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.structure.reading.SectionBody;
import eu.ciechanowiec.adocent.rule.structure.reading.StructuralWords;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a section body holding more words than the configured cap.
 *
 * <p>The body of a section is what stands between its heading and the next heading of any level, so
 * a section that carries subsections is measured on the material written before the first of them.
 * Only the wording is counted: a code listing, a table, an attribute entry and a comment are not
 * prose a reader reads through, and the author-written wording view has already set them aside.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
public record SectionBodyLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("SectionBodyLength");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        StructureReading reading = new StructureReading(parsed);
        DocumentSource masked = reading.masked();
        return reading.bodies().stream()
            .map(body -> finding(body, masked, cap, parsed.document().language()))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(SectionBody body, DocumentSource masked, int cap, Language language) {
        long words = words(body, masked);
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    body.heading().line().written(),
                    WordingCatalog.carried()
                        .formatted(StructureHeadingMessage.LONG_SECTION_BODY, language, counted, cap)
                )
            );
    }

    private static long words(SectionBody body, DocumentSource masked) {
        return body.prose().stream()
            .map(line -> masked.at(line.written().number()).text())
            .mapToLong(text -> new StructuralWords(text).count())
            .sum();
    }
}

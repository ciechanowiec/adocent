package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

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
record SectionBodyLength(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final Pattern WORD = Pattern.compile("[^\\W\\d_]+");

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
            .map(body -> finding(body, masked, cap))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(SectionBody body, DocumentSource masked, int cap) {
        long words = words(body, masked);
        return Optional.of(words)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    body.heading().line().written(),
                    ("Section body holds %d words before the next heading, exceeding the cap of %d; "
                        + "split it into subsections").formatted(counted, cap)
                )
            );
    }

    private static long words(SectionBody body, DocumentSource masked) {
        return body.prose().stream()
            .map(line -> masked.at(line.written().number()).text())
            .mapToLong(text -> WORD.matcher(text).results().count())
            .sum();
    }
}

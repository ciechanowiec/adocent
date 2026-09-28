package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a document whose readability index stands above the configured cap.
 *
 * <p>A sentence that runs on and a word that runs on are the two things a reader carries at once, so
 * a document may trade one against the other and still read easily, and the cap is the cap of the
 * sum rather than of either. {@link ProseMeasure} states how the index is taken.
 *
 * <p>The measurement is of the document, so the finding is raised against the document. The cap
 * differs by language because the same figure means different reading in the two: Polish writes
 * longer words for the same wording, and the built-in cap for Polish allows for that.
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
            .map(measure -> said(parsed.document(), measure, cap))
            .stream()
            .toList();
    }

    private static Finding said(DocumentElement document, ProseMeasure measure, int cap) {
        return Finding.at(
            document,
            ("The readability index of the document is %s, exceeding the cap of %d; shorten the "
                + "sentences or choose shorter words").formatted(measure.written(), cap)
        );
    }
}

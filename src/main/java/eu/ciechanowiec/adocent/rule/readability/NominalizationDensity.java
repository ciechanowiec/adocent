package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Rejects a sentence stacking more nouns built from verbs than the configured cap.
 *
 * <p>Every one of these endings turns an action or a quality into a thing, and a sentence that piles
 * them up has buried what happens under what it is called. The ending is read rather than a list of
 * words, which is what lets the rule object to a nominalization no list ever met, and it is the
 * backstop of the graded list the {@link ConcreteVocabulary} rule scores against for exactly that
 * reason.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record NominalizationDensity(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final Pattern NOMINALIZATION = Pattern.compile(
        "\\b[A-Za-z]+(?:tions?|sions?|ments?|ances?|ences?|ities|ity|ness(?:es)?)\\b"
    );

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("NominalizationDensity");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new EachSentence(this.configuration(), this.id())
            .measured(parsed, NominalizationDensity::finding);
    }

    private static Optional<Finding> finding(DocumentElement sentence, CharSequence wording, int cap) {
        long stacked = NOMINALIZATION.matcher(wording).results().count();
        return Optional.of(stacked)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    sentence,
                    ("Sentence stacks %d nouns built from verbs, exceeding the cap of %d; prefer "
                        + "direct verbs and concrete nouns").formatted(counted, cap)
                )
            );
    }
}

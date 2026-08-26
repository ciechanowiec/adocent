package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a sentence whose graded words are more abstract on average than the configured cap.
 *
 * <p>A sentence carrying fewer than five graded words is left alone, because a mean over four
 * figures says more about which words the list happens to know than about the prose. The
 * specification fixes that floor, so it is not a setting a project can move.
 *
 * <p>The ported {@code concrete-vocabulary} blanked an italic span out before scoring, on the
 * reading that a term written in italics is a term the sentence names rather than one it uses. The
 * specification fixes the contexts a rule about wording leaves out, and italics are not among them,
 * so a word a sentence emphasises is scored here as the word it is.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record ConcreteVocabulary(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final int GRADED_FLOOR = 5;

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("ConcreteVocabulary");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new EachSentence(this.configuration(), this.id())
            .measured(document, ConcreteVocabulary::finding);
    }

    private static Optional<Finding> finding(DocumentElement sentence, String wording, int cap) {
        List<Integer> grades = graded(wording);
        return Optional.of(grades)
            .filter(scored -> scored.size() >= GRADED_FLOOR)
            .map(scored -> new RoundedMean(mean(scored)))
            .filter(mean -> mean.above(cap))
            .map(mean -> said(sentence, mean, grades.size(), cap));
    }

    private static List<Integer> graded(String wording) {
        return new ProseWords(wording)
            .all()
            .stream()
            .map(Abstractness::new)
            .map(Abstractness::grade)
            .flatMap(Optional::stream)
            .toList();
    }

    private static double mean(Collection<Integer> grades) {
        return grades.stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    private static Finding said(DocumentElement sentence, RoundedMean mean, int scored, int cap) {
        return Finding.at(
            sentence,
            ("Sentence averages %s of 100 in abstractness over %d graded words, exceeding the cap "
                + "of %d; anchor it in terms a reader can picture")
                .formatted(mean.written(), scored, cap)
        );
    }
}

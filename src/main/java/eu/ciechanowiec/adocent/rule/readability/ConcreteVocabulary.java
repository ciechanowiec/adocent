package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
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
 * <p>An italic span is scored rather than blanked out. A term written in italics could be read as a
 * term the sentence names rather than one it uses, but the specification fixes the contexts a rule
 * about wording leaves out and italics are not among them, so a word a sentence emphasises is scored
 * as the word it is.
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
    public List<Finding> findings(ParsedDocument parsed) {
        return new EachSentence(this.configuration(), this.id())
            .measured(parsed, (sentence, wording, cap) -> finding(sentence, graded(wording, parsed), cap));
    }

    private static Optional<Finding> finding(DocumentElement sentence, List<Integer> grades, int cap) {
        return Optional.of(grades)
            .filter(scored -> scored.size() >= GRADED_FLOOR)
            .map(scored -> new RoundedMean(mean(scored)))
            .filter(mean -> mean.above(cap))
            .map(mean -> said(sentence, mean, grades.size(), cap));
    }

    private static List<Integer> graded(String wording, ParsedDocument parsed) {
        List<String> words = new ProseWords(wording).all();
        return parsed.document().language() == Language.POLISH
            ? PolishAbstractness.graded(words)
            : words.stream().map(Abstractness::new).map(Abstractness::grade).flatMap(Optional::stream).toList();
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

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.rule.wording.WordedSpan;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Rejects a run of sentences opening with the same word above the configured cap.
 *
 * <p>The ported {@code sentence-opener-runs} counted a run inside one source line, because the style
 * it belonged to had no reading of a document beyond its lines and the project it linted wrote one
 * sentence to a line. A run is counted here over the sentences of a paragraph, which is the stretch
 * of prose a reader reads the repetition across.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record OpenerRuns(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("OpenerRuns");
    }

    @Override
    public List<Finding> findings(Document document) {
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        WordedSpan wording = WordedSpan.of(document);
        return document.body()
            .paragraphs()
            .stream()
            .map(paragraph -> finding(paragraph, wording, cap))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Paragraph paragraph, WordedSpan wording, int cap) {
        return Optional.of(OpenerRun.longest(openers(paragraph, wording)))
            .filter(run -> run.length() > cap)
            .map(
                run -> Finding.at(
                    paragraph,
                    ("%d sentences in a row open with the word '%s', exceeding the cap of %d; vary "
                        + "the sentence openers").formatted(run.length(), run.word(), cap)
                )
            );
    }

    private static List<String> openers(Paragraph paragraph, WordedSpan wording) {
        return paragraph.sentences().stream().map(sentence -> opener(sentence, wording)).toList();
    }

    /*
     * A sentence whose wording is entirely masked away opens with nothing, which is written as the
     * empty word so that the run it stands in ends rather than continuing through it.
     */
    private static String opener(Sentence sentence, WordedSpan wording) {
        return new ProseWords(wording.wording(sentence.span()))
            .all()
            .stream()
            .findFirst()
            .map(word -> word.toLowerCase(Locale.ROOT))
            .orElse("");
    }
}

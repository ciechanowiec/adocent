package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Rejects a run of sentences opening with the same word above the configured cap.
 *
 * <p>A run is counted over the sentences of a paragraph rather than over the sentences written on
 * one source line. A paragraph is the stretch of prose a reader reads the repetition across, and the
 * line breaks an author wrote inside it are invisible to them.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record OpenerRuns(EffectiveConfiguration configuration) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("OpenerRuns");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        WordedSpan wording = WordedSpan.of(parsed);
        return document.body()
            .paragraphs()
            .stream()
            .map(paragraph -> finding(paragraph, wording.within(paragraph.location()), cap, document.language()))
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Paragraph paragraph, WordedSpan wording, int cap, Language language) {
        return Optional.of(OpenerRun.longest(openers(paragraph, wording)))
            .filter(run -> run.length() > cap)
            .map(
                run -> Finding.at(
                    paragraph,
                    WordingCatalog.carried().formatted(
                        ReadabilityMessage.OPENER_RUN, language, run.length(), run.word(), cap
                    )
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

package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ReadabilityMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.AnalyzedToken;

/**
 * Rejects a sentence stacking more nouns built from verbs than the configured cap.
 *
 * <p>Every one of these endings turns an action or a quality into a thing, and a sentence that piles
 * them up has buried what happens under what it is called. The ending is read rather than a list of
 * words, which is what lets the rule object to a nominalization no list ever met, and it is the
 * backstop of the graded list the {@link ConcreteVocabulary} rule scores against for exactly that
 * reason.
 *
 * <p>A Polish ending is read through the dictionary instead, because a Polish ending such as -anie
 * also closes verbs, adverbs and the cases of ordinary nouns, as in zostanie, zdecydowanie and
 * ekranie. The dictionary names verbal nouns directly.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record NominalizationDensity(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final Pattern NOMINALIZATION = Pattern.compile(
        "(?U)\\b[A-Za-z]+(?:tions?|sions?|ments?|ances?|ences?|ities|ity|ness(?:es)?)\\b"
    );

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern ABSTRACT_LEMMA = Pattern.compile("\\p{Ll}\\p{L}*(?:ość|cja|sja|zja)");

    private static final WordReadings POLISH = new WordReadings(Language.POLISH);

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("NominalizationDensity");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        boolean polish = language == Language.POLISH;
        return new EachSentence(this.configuration(), this.id())
            .measured(parsed, (sentence, wording, cap) -> finding(sentence, counted(wording, polish), cap, language));
    }

    private static long counted(CharSequence wording, boolean polish) {
        if (polish) {
            return WORD.matcher(wording).results().map(MatchResult::group).filter(NominalizationDensity::nominal)
                .count();
        }
        return NOMINALIZATION.matcher(wording).results().count();
    }

    /*
     * A Polish word counts when every reading the dictionary gives it is a noun and one of them is a
     * verbal noun or a noun whose lemma ends in -ość, -cja, -sja or -zja. A word that also reads as a
     * verb or an adverb, such as zostanie or zdecydowanie, is left uncounted, and so is a proper name.
     */
    private static boolean nominal(String word) {
        List<AnalyzedToken> readings = POLISH.of(word);
        return !readings.isEmpty()
            && readings.stream().allMatch(reading -> WordReadings.tagged(reading, "subst") || verbal(reading))
            && readings.stream().anyMatch(
                reading -> verbal(reading) || ABSTRACT_LEMMA.matcher(WordReadings.lemma(reading)).matches()
            );
    }

    private static boolean verbal(AnalyzedToken reading) {
        return WordReadings.tagged(reading, "ger");
    }

    private static Optional<Finding> finding(DocumentElement sentence, long stacked, int cap, Language language) {
        return Optional.of(stacked)
            .filter(counted -> counted > cap)
            .map(
                counted -> Finding.at(
                    sentence,
                    WordingCatalog.carried().formatted(ReadabilityMessage.NOMINALIZATIONS, language, counted, cap)
                )
            );
    }
}

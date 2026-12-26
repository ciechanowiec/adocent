package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A participle modifying the bare noun object of a verb mistaken for a passive complement.
 *
 * <p>In {@code Save required output with the sample files}, the sentence disambiguator discards
 * the participle reading of {@code required}. The dictionary retains it. A mass or plural noun reading and a
 * directly preceding verb from the nominal-object family below establish the object phrase.
 * These verbs take the material being saved, stored or conveyed as their
 * object. Auxiliaries and verbs taking passive complements establish no such construction.
 *
 * <p>The disambiguator can also read a finite verb such as {@code stored} only as an adjective.
 * Its dictionary verb reading is recovered only after an explicit noun or pronoun subject, or
 * the perfect auxiliary {@code have}.
 * A dictionary base form opening the sentence can also establish an imperative, even when the
 * analyzer reads {@code Store} only as a noun. A noun-only {@code store} or {@code record} inside
 * a larger phrase establishes no governing verb.
 */
@UtilityClass
final class BareParticiple {

    private static final WordReadings WORDS = new WordReadings(Language.ENGLISH);

    private static final Set<String> NOMINAL_OBJECT = Set.of(
        "archive", "collect", "copy", "display", "export", "import", "include", "load",
        "record", "retain", "save", "store"
    );

    /**
     * Keeps a match unless a lexical verb governs a bare noun modified by a dictionary participle.
     *
     * @param match the upstream match before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !"NEEDS_FIXED[1]".equals(match.getRule().getFullId()) || !object(match);
    }

    private static boolean object(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = PatternTokens.of(match);
        boolean nominal = tokens.size() == 2 && bare(tokens.getLast()) && participle(tokens.getFirst());
        return nominal && governed(MarkedTokens.before(match, tokens.getFirst()));
    }

    private static boolean bare(AnalyzedTokenReadings noun) {
        return noun.hasPosTag("NNS") || noun.hasPosTagStartingWith("NN:U");
    }

    private static boolean participle(AnalyzedTokenReadings token) {
        return WORDS.of(token.getToken()).stream().anyMatch(reading -> WordReadings.tagged(reading, "VBN"));
    }

    private static boolean governed(List<AnalyzedTokenReadings> before) {
        return !before.isEmpty() && predicate(before);
    }

    private static boolean predicate(List<AnalyzedTokenReadings> before) {
        AnalyzedTokenReadings governor = before.getLast();
        boolean verbal = governor.hasPosTagStartingWith("VB");
        boolean recovered = governor.hasPosTagStartingWith("JJ") && predicateBefore(before);
        boolean context = verbal || recovered || imperative(before);
        return context && transitive(governor);
    }

    private static boolean imperative(List<AnalyzedTokenReadings> before) {
        return before.size() == 1 && WORDS.of(before.getFirst().getToken()).stream()
            .anyMatch(reading -> "VB".equals(reading.getPOSTag()));
    }

    private static boolean predicateBefore(List<AnalyzedTokenReadings> before) {
        return before.size() > 1 && introduced(before.get(before.size() - 2));
    }

    private static boolean introduced(AnalyzedTokenReadings token) {
        boolean perfect = token.getReadings().stream().anyMatch(
            reading -> WordReadings.tagged(reading, "VB") && "have".equals(WordReadings.lemma(reading))
        );
        return subject(token) || perfect;
    }

    private static boolean subject(AnalyzedTokenReadings token) {
        return token.hasPosTagStartingWith("NN") || token.hasPosTag("PRP");
    }

    private static boolean transitive(AnalyzedTokenReadings governor) {
        return WORDS.of(governor.getToken()).stream()
            .filter(reading -> WordReadings.tagged(reading, "VB"))
            .anyMatch(reading -> NOMINAL_OBJECT.contains(WordReadings.lemma(reading)));
    }
}

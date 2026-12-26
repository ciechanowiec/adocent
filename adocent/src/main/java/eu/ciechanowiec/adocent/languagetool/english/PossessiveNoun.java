package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.SequencedCollection;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A determined noun possessive whose noun reading the sentence disambiguator discarded.
 *
 * <p>The second {@code VERB_APOSTROPHE_S} pattern already exempts nouns. However, the sentence
 * analysis can remove the noun reading from a word such as {@code request} after {@code either},
 * leaving only its verb reading. The unchanged dictionary still supplies the noun. A determiner
 * immediately before that noun and a nominal head after its possessive marker establish the
 * alternative reading when a verb or preposition governs the phrase, as in {@code reads either
 * request's cookie} and {@code reads either report's title}. A governing verb must directly follow
 * a noun or personal pronoun that supplies a possible subject. This leaves {@code The reports
 * either request's cookies} checked even though {@code reports} also carries a verb reading.
 *
 * <p>Only this pattern is filtered. The first pattern recognizes pronoun subjects and retains
 * errors such as {@code It either request's cookies or rejects them}, where {@code either} also
 * carries a determiner reading but introduces coordinated verbs. A plural subject before
 * {@code either} supplies no governing verb or preposition, so {@code The servers either request's
 * cookies or reject them} also retains its finding. Missing heads, intervening punctuation and
 * words the dictionary knows only as verbs retain the finding.
 */
@UtilityClass
final class PossessiveNoun {

    private static final String PATTERN = "VERB_APOSTROPHE_S[2]";

    /**
     * Keeps a match unless a determined dictionary noun possesses the following nominal head.
     *
     * @param match the original upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !possessive(match);
    }

    private static boolean possessive(RuleMatch match) {
        AnalyzedTokenReadings owner = PatternTokens.of(match).getFirst();
        List<AnalyzedTokenReadings> tokens = Arrays.asList(match.getSentence().getTokensWithoutWhitespace());
        return determined(tokens, owner) && noun(owner) && head(tokens, PatternTokens.end(match));
    }

    private static boolean determined(SequencedCollection<AnalyzedTokenReadings> tokens, AnalyzedTokenReadings owner) {
        SequencedCollection<AnalyzedTokenReadings> reversed = tokens.reversed();
        List<AnalyzedTokenReadings> before = reversed.stream()
            .filter(token -> token.getEndPos() <= owner.getStartPos())
            .toList();
        return before.size() > 1 && before.getFirst().hasPosTag("DT")
            && governing(before.subList(1, before.size()));
    }

    private static boolean governing(List<AnalyzedTokenReadings> before) {
        AnalyzedTokenReadings governor = before.getFirst();
        boolean predicate = governor.hasPosTagStartingWith("VB") && before.size() > 1 && subject(before.get(1));
        return governor.hasPosTag("IN") || predicate;
    }

    private static boolean subject(AnalyzedTokenReadings token) {
        return token.hasPosTagStartingWith("NN") || token.hasPosTag("PRP");
    }

    private static boolean noun(AnalyzedTokenReadings owner) {
        return new WordReadings(Language.ENGLISH).of(owner.getToken()).stream()
            .anyMatch(reading -> WordReadings.tagged(reading, "NN"));
    }

    private static boolean head(Collection<AnalyzedTokenReadings> tokens, int after) {
        return tokens.stream().filter(token -> token.getStartPos() >= after)
            .dropWhile(PossessiveNoun::modifier)
            .findFirst().filter(token -> token.hasPosTagStartingWith("NN")).isPresent();
    }

    private static boolean modifier(AnalyzedTokenReadings token) {
        return !token.hasPosTagStartingWith("NN")
            && (token.hasPosTagStartingWith("JJ") || token.hasPosTag("VBN"));
    }
}

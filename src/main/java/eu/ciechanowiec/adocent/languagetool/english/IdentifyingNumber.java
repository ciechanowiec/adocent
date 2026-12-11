package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A number that names a thing rather than counting it.
 *
 * <p>LanguageTool's {@code CD_NN} rule reads a number written before a singular noun as the count of
 * that noun and asks for the plural. Technical prose writes a number that names instead: the status a
 * server answered with, the port a service listens on, the identifier a record carries. A determiner
 * opening the phrase settles which of the two it is, because a phrase opening with {@code an} holds
 * one thing however large the number inside it is.
 *
 * <p>LanguageTool already reads it that way where the determiner stands next to the number, and
 * leaves {@code the 555 timer} alone. It stops reading it that way as soon as a modifier stands
 * between them, and objects to {@code an absent 555 timer}, which is the same phrase with one
 * adjective added. The determiner is therefore looked for past the modifiers written after it. A
 * number no determiner introduces, as in {@code We removed 12 timer}, is the count the rule takes it
 * for and the finding stands.
 */
@UtilityClass
final class IdentifyingNumber {

    private static final String RULE = "CD_NN";

    private static final String DETERMINER = "DT";

    private static final List<String> MODIFIER = List.of("JJ", "NN", "CD");

    /**
     * Keeps a match unless a determiner introduces the phrase the number stands in.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !introduced(tokensBefore(match));
    }

    /*
     * The tokens standing before the noun, latest first, so that the walk reads outwards from the
     * noun the rule objected to.
     */
    private static List<AnalyzedTokenReadings> tokensBefore(RuleMatch match) {
        List<AnalyzedTokenReadings> written = Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getEndPos() <= match.getFromPos())
            .toList();
        return written.reversed();
    }

    /*
     * The phrase the noun belongs to is introduced by a determiner when one stands before it with
     * nothing but modifiers in between. The number the rule read as the count of the noun is one of
     * those modifiers, so the walk steps over it along with the adjectives written beside it.
     */
    private static boolean introduced(Collection<AnalyzedTokenReadings> before) {
        return before.stream()
            .dropWhile(IdentifyingNumber::modifier)
            .findFirst()
            .filter(token -> token.hasPosTagStartingWith(DETERMINER))
            .isPresent();
    }

    private static boolean modifier(AnalyzedTokenReadings reading) {
        return MODIFIER.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}

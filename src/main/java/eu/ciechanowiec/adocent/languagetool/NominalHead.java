package eu.ciechanowiec.adocent.languagetool;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The head of a determined noun phrase read as the verb of the name before it.
 *
 * <p>LanguageTool's {@code HE_VERB_AGR} rule reads a base-form verb standing after a singular proper
 * name as that name's predicate and asks for agreement. Technical prose stacks names into a noun
 * phrase whose head is a word the dictionary also holds to be a verb, as in {@code the separate Test
 * Page capture}. A determiner opening the phrase and a finite verb standing later in the sentence
 * settle which of the two it is, because the phrase already has its predicate and the head word only
 * names what the phrase is about.
 *
 * <p>LanguageTool reads it that way already where the finite verb stands next to the head, and leaves
 * {@code the separate Test Page capture measured 3.4 MB} alone. It stops reading it that way as soon
 * as a prepositional phrase separates the two, and objects to the same wording with a date written
 * between them. A head no determiner introduces, as in {@code Test Page capture on 2026-08-18
 * measured 3.4 MB}, opens no phrase the determiner proves and the finding stands, and so does a head
 * the dictionary holds to be a verb alone.
 */
@UtilityClass
final class NominalHead {

    private static final String RULE = "HE_VERB_AGR";

    private static final String DETERMINER = "DT";

    private static final String NOUN = "NN";

    private static final List<String> MODIFIER = List.of("JJ", "NN", "CD");

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    /**
     * Keeps a match unless the matched word heads a determined noun phrase the sentence predicates.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId())
            || !nominal(match)
            || !introduced(tokensBefore(match))
            || !predicated(tokensAfter(match));
    }

    /*
     * The word the rule objected to is the head of a noun phrase only where the dictionary holds it
     * to be a noun as well as a verb.
     */
    private static boolean nominal(RuleMatch match) {
        return tokensWithin(match).stream().anyMatch(token -> token.hasPosTagStartingWith(NOUN));
    }

    private static List<AnalyzedTokenReadings> tokensWithin(RuleMatch match) {
        return tokens(match)
            .filter(token -> token.getStartPos() >= match.getFromPos())
            .filter(token -> token.getEndPos() <= match.getToPos())
            .toList();
    }

    /*
     * The tokens standing before the head, latest first, so that the walk reads outwards from the
     * word the rule objected to.
     */
    private static List<AnalyzedTokenReadings> tokensBefore(RuleMatch match) {
        return tokens(match).filter(token -> token.getEndPos() <= match.getFromPos()).toList().reversed();
    }

    private static List<AnalyzedTokenReadings> tokensAfter(RuleMatch match) {
        return tokens(match).filter(token -> token.getStartPos() >= match.getToPos()).toList();
    }

    private static Stream<AnalyzedTokenReadings> tokens(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()));
    }

    /*
     * The phrase the head belongs to is introduced by a determiner when one stands before it with
     * nothing but modifiers in between. The proper name the rule read as the subject is one of those
     * modifiers, so the walk steps over it along with the adjectives written beside it.
     */
    private static boolean introduced(Collection<AnalyzedTokenReadings> before) {
        return before.stream()
            .dropWhile(NominalHead::modifier)
            .findFirst()
            .filter(token -> token.hasPosTagStartingWith(DETERMINER))
            .isPresent();
    }

    /*
     * The sentence states its predicate elsewhere when a finite verb stands after the phrase, which
     * leaves the head word nothing to predicate.
     */
    private static boolean predicated(Collection<AnalyzedTokenReadings> after) {
        return after.stream().anyMatch(NominalHead::finite);
    }

    private static boolean modifier(AnalyzedTokenReadings reading) {
        return MODIFIER.stream().anyMatch(reading::hasPosTagStartingWith);
    }

    private static boolean finite(AnalyzedTokenReadings reading) {
        return FINITE.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}

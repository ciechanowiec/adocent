package eu.ciechanowiec.adocent.languagetool.english;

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
 * <p>Several of LanguageTool's agreement rules read a word inside a noun phrase as the predicate of
 * the word before it and ask for agreement between the two. Technical prose stacks nouns into a
 * phrase whose head is a word the dictionary also holds to be a verb, as in {@code the separate Test
 * Page capture} or {@code the delivery lead}. A determiner opening the phrase and a finite verb
 * standing elsewhere in the sentence settle which of the two it is, because the phrase already has
 * its predicate and the head word only names what the phrase is about. The three rules named here
 * fail in that one way, so they are answered by that one reading rather than by three of them.
 *
 * <p>The predicate is looked for on both sides of the phrase, because which side it stands on is
 * what tells a subject from an object rather than what tells a phrase from a clause. It follows the
 * phrase in {@code the separate Test Page capture measured 3.4 MB} and precedes it in {@code the
 * alternative holds the completed WordPress build}, and the head names what the phrase is about in
 * either. A head no determiner introduces, as in {@code Test Page capture on 2026-08-18 measured 3.4
 * MB}, opens no phrase the determiner proves and the finding stands. So does a head the dictionary
 * holds to be a verb alone, and so does a sentence stating no other predicate at all, as in
 * {@code The delivery lead the project}, where the flagged word is the only verb the sentence has.
 */
@UtilityClass
final class NominalHead {

    /*
     * The agreement rules that read the head of a determined noun phrase as a verb. Each of them
     * matches a different part of the phrase, and the reading below judges the phrase rather than
     * the match, so one list serves all three.
     */
    private static final List<String> RULES = List.of(
        "HE_VERB_AGR", "PCT_SINGULAR_NOUN_PLURAL_VERB_AGREEMENT", "SUBJECT_VERB_AGREEMENT"
    );

    private static final String DETERMINER = "DT";

    private static final String NOUN = "NN";

    /*
     * What may stand between the determiner and the head: an adjective, a noun, a number, and a
     * past participle, which technical prose writes attributively as in the completed build.
     */
    private static final List<String> MODIFIER = List.of("JJ", "NN", "CD", "VBN");

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    /**
     * Keeps a match unless the matched word heads a determined noun phrase with nothing to predicate.
     *
     * <p>Prose that continues the wording introducing it states no predicate of its own at all, so a
     * word inside a noun phrase there is a noun by construction. Prose standing as a sentence has to
     * show its predicate somewhere outside the phrase before the head is read as naming rather than
     * as stating.
     *
     * @param match    the LanguageTool match to judge
     * @param standing whether the prose stands as a sentence rather than continuing one
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match, boolean standing) {
        boolean read = RULES.contains(match.getRule().getId());
        boolean phrase = nominal(match) && introduced(tokensBefore(match));
        boolean spare = !standing || predicated(match);
        return !(read && phrase && spare);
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
     * The sentence states its predicate elsewhere when a finite verb stands outside the phrase on
     * either side of it, which leaves the head word nothing to predicate.
     */
    private static boolean predicated(RuleMatch match) {
        return Stream.concat(tokensBefore(match).stream(), tokensAfter(match).stream())
            .anyMatch(NominalHead::finite);
    }

    private static boolean modifier(AnalyzedTokenReadings reading) {
        return MODIFIER.stream().anyMatch(reading::hasPosTagStartingWith);
    }

    private static boolean finite(AnalyzedTokenReadings reading) {
        return FINITE.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}

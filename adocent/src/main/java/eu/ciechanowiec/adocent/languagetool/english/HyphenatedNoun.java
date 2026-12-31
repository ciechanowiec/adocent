package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A hyphenated sign or log compound that its own sentence proves to be a noun.
 *
 * <p>The upstream {@code SIGN_IN} rule trusts a verb-phrase chunk tag. The pinned OpenNLP runtime
 * can assign that tag to the noun in {@code the next sign-in asks}, so phrase membership alone
 * cannot establish verb use. Two constructions establish a noun independently of the chunk tags. In
 * the first, a determiner stands before the compound and a finite predicate after it. In the second,
 * the numeral {@code one} counts the compound and a relative clause describes it, as in {@code one
 * sign-in that the application keeps}. The numeral alone proves nothing, because it also names a
 * thing, as in {@code members of team one sign-in that way}.
 *
 * <p>Only adjectives may stand between the compound and the word that introduces it, and only
 * adverbs between a determined compound and its predicate. The verb of the relative clause may also
 * follow a subject of its own, which consists of opening determiners and then nouns, adjectives,
 * pronouns, numerals, possessive endings and adverbs. Any other word before the verb, such as a
 * preposition or a conjunction, leaves the match a finding.
 */
@UtilityClass
final class HyphenatedNoun {

    private static final String ONE = "one";

    private static final String ADVERB = "RB";

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    private static final List<String> NOMINAL = List.of("NN", "JJ", "PRP", "CD", "POS");

    /**
     * Keeps a match unless the compound is a determined subject or a counted noun with a relative clause.
     *
     * @param match the original upstream match, before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !"SIGN_IN".equals(match.getRule().getId()) || MarkedTokens.of(match).stream()
            .noneMatch(compound -> nominal(match, compound));
    }

    private static boolean nominal(RuleMatch match, AnalyzedTokenReadings compound) {
        List<AnalyzedTokenReadings> after = MarkedTokens.after(match, compound);
        return introducing(match, compound)
            .filter(token -> counting(token) ? described(after) : determining(token) && predicated(after))
            .isPresent();
    }

    /*
     * The dictionary also reads the numeral as an adjective, so the walk over the adjectives stops at it.
     */
    private static Optional<AnalyzedTokenReadings> introducing(RuleMatch match, AnalyzedTokenReadings compound) {
        return MarkedTokens.before(match, compound).reversed().stream()
            .dropWhile(token -> token.hasPosTagStartingWith("JJ") && !counting(token))
            .findFirst();
    }

    private static boolean counting(AnalyzedTokenReadings token) {
        return ONE.equalsIgnoreCase(token.getToken()) && token.hasPosTag("CD");
    }

    private static boolean determining(AnalyzedTokenReadings token) {
        return token.hasPosTag("DT") || token.hasPosTag("PRP$");
    }

    private static boolean predicated(List<AnalyzedTokenReadings> tokens) {
        return tokens.stream()
            .dropWhile(token -> token.hasPosTagStartingWith(ADVERB))
            .findFirst()
            .filter(HyphenatedNoun::finite)
            .isPresent();
    }

    /*
     * LanguageTool leaves the pronoun reading on the word that opens a relative clause and removes it
     * from the determiner of "that evening". It also leaves it on the adverb of "that often", so the
     * clause has to show its verb, either at once or after a subject of its own.
     */
    private static boolean described(List<AnalyzedTokenReadings> after) {
        List<AnalyzedTokenReadings> clause = after.stream().skip(1).toList();
        return after.stream().limit(1).anyMatch(token -> token.hasPosTag("WP"))
            && (predicated(clause) || predicatedSubject(clause));
    }

    private static boolean predicatedSubject(List<AnalyzedTokenReadings> clause) {
        List<AnalyzedTokenReadings> subject = clause.stream().dropWhile(HyphenatedNoun::determining).toList();
        return subject.stream().limit(1).anyMatch(HyphenatedNoun::naming)
            && subject.stream().skip(1)
                .dropWhile(token -> !finite(token) && (naming(token) || token.hasPosTagStartingWith(ADVERB)))
                .findFirst()
                .filter(HyphenatedNoun::finite)
                .isPresent();
    }

    private static boolean naming(AnalyzedTokenReadings token) {
        return NOMINAL.stream().anyMatch(token::hasPosTagStartingWith);
    }

    private static boolean finite(AnalyzedTokenReadings token) {
        return FINITE.stream().anyMatch(token::hasPosTag);
    }
}

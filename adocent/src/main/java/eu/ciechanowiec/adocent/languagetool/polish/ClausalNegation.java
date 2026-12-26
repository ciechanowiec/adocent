package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A Polish negation whose scope ends before a following conjunction.
 *
 * <p>The upstream rule also reaches from a negated predicate into a separate clause, from one
 * explanation into its paired explanation, or from a closed relative clause into a positive
 * instruction followed by {@code a nie}. These structures preserve the conjunction. Negated
 * nominal alternatives and corrective objects keep the upstream finding.
 */
@UtilityClass
final class ClausalNegation {

    private static final String RULE = "NIE_A";

    private static final String COMMA = ",";

    private static final Pattern NOMINATIVE = Pattern.compile("(?:adj|subst):[^:]+:(?:[^:]*\\.)?nom(?:\\.[^:]*)?:.*");

    /**
     * Keeps the finding unless the earlier negation belongs to a separate construction.
     *
     * @param match the upstream match before source offsets are restored
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !separate(match);
    }

    private static boolean separate(RuleMatch match) {
        List<AnalyzedTokenReadings> before = PatternTokens.of(match).stream()
            .takeWhile(token -> token.getStartPos() < PatternTokens.start(match)).toList();
        return before.stream().skip(1).dropWhile(token -> token.hasPosTagStartingWith("adv"))
            .findFirst().filter(PolishPredicate::finite)
            .filter(predicate -> separate(match, before, predicate)).isPresent();
    }

    private static boolean separate(
        RuleMatch match, List<AnalyzedTokenReadings> before, AnalyzedTokenReadings predicate
    ) {
        List<AnalyzedTokenReadings> after = sentence(match).stream()
            .filter(token -> token.getStartPos() >= PatternTokens.end(match)).toList();
        return PolishClauseSubject.independent(predicate, after)
            || returnedContrast(before, after)
            || pairedExplanation(match, before, after);
    }

    private static boolean returnedContrast(List<AnalyzedTokenReadings> before, List<AnalyzedTokenReadings> after) {
        boolean negativeAlternative = after.stream().findFirst()
            .filter(token -> "nie".equalsIgnoreCase(token.getToken())).isPresent();
        boolean closed = before.stream().filter(token -> COMMA.equals(token.getToken())).count() > 1
            && COMMA.equals(before.getLast().getToken());
        List<AnalyzedTokenReadings> instruction = before.reversed().stream().skip(1)
            .takeWhile(token -> !COMMA.equals(token.getToken())).toList();
        boolean adverbial = !instruction.isEmpty()
            && instruction.stream().allMatch(token -> token.hasPosTagStartingWith("adv"));
        return negativeAlternative && closed && adverbial;
    }

    private static boolean pairedExplanation(
        RuleMatch match, List<AnalyzedTokenReadings> before, List<AnalyzedTokenReadings> after
    ) {
        return IntStream.range(1, after.size() - 1)
            .filter(index -> "-".equals(after.get(index).getToken()))
            .filter(index -> after.get(index + 1).hasPosTagStartingWith("comp"))
            .filter(index -> after.subList(0, index).stream().allMatch(ClausalNegation::nominative))
            .anyMatch(index -> earlierExplanation(match, before.getFirst(), after.get(index + 1)));
    }

    private static boolean earlierExplanation(
        RuleMatch match, AnalyzedTokenReadings negation, AnalyzedTokenReadings conjunction
    ) {
        List<AnalyzedTokenReadings> preceding = sentence(match).stream()
            .takeWhile(token -> token.getStartPos() < negation.getStartPos()).toList();
        return IntStream.range(1, preceding.size())
            .filter(index -> preceding.get(index).hasPosTagStartingWith("comp"))
            .filter(index -> preceding.get(index).getToken().equalsIgnoreCase(conjunction.getToken()))
            .filter(index -> COMMA.equals(preceding.get(index - 1).getToken()))
            .anyMatch(index -> preceding.subList(0, index - 1).stream().anyMatch(PolishPredicate::finite));
    }

    private static boolean nominative(AnalyzedTokenReadings token) {
        return token.getReadings().stream().flatMap(reading -> Optional.ofNullable(reading.getPOSTag()).stream())
            .anyMatch(tag -> NOMINATIVE.matcher(tag).matches());
    }

    private static List<AnalyzedTokenReadings> sentence(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart()).toList();
    }
}

package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A purpose-clause opener followed by an independent nominal comparison.
 *
 * <p>The first {@code tak} belongs to {@code tak aby}, {@code tak by} or {@code tak żeby}.
 * It cannot introduce a later {@code jak} comparison as well. Another comparative opener or a
 * non-nominal continuation leaves the punctuation finding in place.
 */
@UtilityClass
final class PurposeComparison {

    private static final String RULE = "ROWNIE_JAK[1]";

    private static final Set<String> PURPOSE = Set.of("aby", "by", "żeby");

    /**
     * Keeps a match unless the purpose opener and the short comparison have independent roles.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getFullId()) || !independent(match);
    }

    private static boolean independent(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        return endsWithJak(marked)
            && purpose(MarkedTokens.before(match, marked.getLast()))
            && nominal(MarkedTokens.after(match, marked.getLast()));
    }

    private static boolean endsWithJak(List<AnalyzedTokenReadings> marked) {
        return !marked.isEmpty() && "jak".equalsIgnoreCase(marked.getLast().getToken());
    }

    private static boolean purpose(List<AnalyzedTokenReadings> before) {
        int opener = IntStream.range(0, before.size()).filter(index -> comparison(before.get(index)))
            .reduce((_, last) -> last).orElse(-1);
        boolean followed = opener >= 0 && opener + 1 < before.size();
        return followed && "tak".equalsIgnoreCase(before.get(opener).getToken())
            && PURPOSE.contains(before.get(opener + 1).getToken());
    }

    private static boolean comparison(AnalyzedTokenReadings token) {
        return "tak".equalsIgnoreCase(token.getToken()) || "równie".equalsIgnoreCase(token.getToken());
    }

    private static boolean nominal(List<AnalyzedTokenReadings> after) {
        List<AnalyzedTokenReadings> phrase = after.stream()
            .takeWhile(token -> !token.getToken().matches("\\p{P}+")).toList();
        return !phrase.isEmpty() && phrase.stream().allMatch(PurposeComparison::nominalWord)
            && PolishForm.of(phrase.getFirst().getToken()).stream().anyMatch(form -> agreed(phrase, form));
    }

    private static boolean nominalWord(AnalyzedTokenReadings token) {
        boolean nominal = token.hasPosTagStartingWith("adj:") || token.hasPosTagStartingWith("subst:");
        return nominal && !token.hasPosTagStartingWith("verb:");
    }

    private static boolean agreed(List<AnalyzedTokenReadings> phrase, PolishForm first) {
        return first.numbers().stream().anyMatch(
            number -> first.cases().stream().anyMatch(
                grammaticalCase -> first.genders().stream().anyMatch(
                    gender -> shared(
                        phrase, new PolishForm(first.kind(), Set.of(number), Set.of(grammaticalCase), Set.of(gender))
                    )
                )
            )
        );
    }

    private static boolean shared(List<AnalyzedTokenReadings> phrase, PolishForm reading) {
        return phrase.stream().allMatch(
            token -> PolishForm.of(token.getToken()).stream().anyMatch(form -> PolishForm.agree(reading, form))
        );
    }
}

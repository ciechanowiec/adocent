package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A modal question whose subject stands between the modal and its base-form predicate.
 *
 * <p>LanguageTool's {@code MD_BASEFORM} rule can read the first modifier of an inverted subject as
 * the verb governed by the modal. In {@code Can required changes be applied?}, {@code required
 * changes} is the subject and {@code be} is the base-form predicate. Requiring the modal to be the
 * first author token, a nominal continuation with a noun, and a later exact {@code VB} separates
 * that question from a declarative error such as {@code We can delivered packages tomorrow} and an
 * incomplete question such as {@code Can delivered packages tomorrow?}.
 */
@UtilityClass
final class ModalInversion {

    private static final String RULE = "MD_BASEFORM";

    private static final List<String> NOMINAL = List.of("NN", "JJ", "CD", "POS");

    /**
     * Keeps a match unless the surrounding sentence proves an inverted modal subject.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !inversion(match);
    }

    private static boolean inversion(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = tokens(match);
        return initialModal(tokens, match) && subjectBeforeBase(tokensAfter(tokens, match));
    }

    private static List<AnalyzedTokenReadings> tokens(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .toList();
    }

    private static boolean initialModal(List<AnalyzedTokenReadings> tokens, RuleMatch match) {
        List<AnalyzedTokenReadings> before = tokens.stream()
            .filter(reading -> !reading.getToken().isBlank())
            .filter(reading -> reading.getStartPos() < match.getFromPos())
            .toList();
        return before.size() == 1 && before.getFirst().hasPosTagStartingWith("MD");
    }

    private static List<AnalyzedTokenReadings> tokensAfter(
        List<AnalyzedTokenReadings> tokens, RuleMatch match
    ) {
        return tokens.stream()
            .filter(reading -> reading.getStartPos() >= match.getToPos())
            .toList();
    }

    /*
     * The scan stops at the first token that is the base form or is not nominal. A base form there
     * closes the subject, and the subject holds a noun when one of the tokens before it is tagged so.
     */
    private static boolean subjectBeforeBase(List<AnalyzedTokenReadings> tokens) {
        int stop = IntStream.range(0, tokens.size())
            .filter(index -> baseForm(tokens.get(index)) || !nominal(tokens.get(index)))
            .findFirst()
            .orElse(tokens.size());
        boolean base = stop < tokens.size() && baseForm(tokens.get(stop));
        return base && tokens.subList(0, stop).stream().anyMatch(reading -> reading.hasPosTagStartingWith("NN"));
    }

    private static boolean baseForm(AnalyzedTokenReadings reading) {
        return reading.getReadings().stream().anyMatch(item -> "VB".equals(item.getPOSTag()));
    }

    private static boolean nominal(AnalyzedTokenReadings reading) {
        return NOMINAL.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}

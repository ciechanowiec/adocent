package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * Code delimiters mistaken for repeated words on either side of a comma and a conjunction.
 *
 * <p>The second Polish comma pattern compares two identical tokens. The closing backtick of one
 * code span and the opening backtick of the next satisfy that comparison without repeating any
 * wording. Both boundaries must belong to complete spans. A span introduced by the prepositions
 * named in the first upstream pattern still needs its comma checked. Other repeated words and
 * prepositional constructions retain their findings.
 */
@UtilityClass
public final class CodeBoundaryRepetition {

    private static final String PATTERN = "PRZECINEK_A[2]";

    private static final Pattern CODE = Pattern.compile(
        "(?<![\\\\`])(?<delimiter>``?)(?!`)[^`\\r\\n]+(?<!\\\\)\\k<delimiter>(?!`)"
    );

    private static final Pattern BETWEEN = Pattern.compile("(?iu)(?<!\\p{L})(?:po)?między\\h+$");

    /**
     * Keeps the finding unless its repeated tokens close and open complete code spans.
     *
     * @param match the upstream match before source offsets are restored
     * @return whether the match remains a finding
     */
    public static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !betweenSpans(match);
    }

    private static boolean betweenSpans(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .filter(sentence -> independent(sentence.getText(), PatternTokens.start(match), PatternTokens.end(match)))
            .isPresent();
    }

    private static boolean independent(String sentence, int from, int until) {
        List<MatchResult> spans = CODE.matcher(sentence).results().toList();
        return spans.stream()
            .filter(span -> span.end() == from + 1)
            .filter(span -> !BETWEEN.matcher(sentence.substring(0, span.start())).find())
            .anyMatch(_ -> spans.stream().anyMatch(span -> span.start() == until - 1));
    }
}

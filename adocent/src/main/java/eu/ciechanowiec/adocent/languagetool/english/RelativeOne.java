package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Bare {@code one} followed by an omitted-object relative clause.
 *
 * <p>LanguageTool's first {@code IF_OF} pattern stops after {@code be one the}, so it reads both a
 * missing {@code of} in {@code one the most talented students} and the sound relative construction
 * {@code one the vendor requires} as the same error. In the second construction, {@code the vendor}
 * is a nominal subject followed by the finite verb {@code requires}, and the object relative pronoun
 * before that subject is permissibly omitted. The explicit typos {@code one if the} and
 * {@code one off the}, every other pattern of the rule, and a noun phrase carrying no finite verb
 * remain checked.
 */
@UtilityClass
final class RelativeOne {

    private static final String PATTERN = "IF_OF[1]";

    private static final String ONE = "one";

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    private static final List<String> NOMINAL = List.of("NN", "JJ", "RB", "CD", "POS");

    /**
     * Keeps a match unless its following tokens prove the omitted-object relative construction.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId())
            || !ONE.equalsIgnoreCase(matched(match))
            || !relativeClause(tokensAfter(match));
    }

    private static String matched(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .map(sentence -> sentence.getText().substring(match.getFromPos(), match.getToPos()))
            .orElse("");
    }

    private static List<AnalyzedTokenReadings> tokensAfter(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> token.getStartPos() >= match.getToPos())
            .toList();
    }

    /*
     * The scan starts after the matched word and stops at the first token that is a finite verb or is
     * not nominal. A finite verb there closes the clause, and the clause holds a noun when one of the
     * tokens before it is tagged so.
     */
    private static boolean relativeClause(List<AnalyzedTokenReadings> tokens) {
        int stop = IntStream.range(1, tokens.size())
            .filter(index -> finiteVerb(tokens.get(index)) || !nominal(tokens.get(index)))
            .findFirst()
            .orElse(tokens.size());
        boolean verb = stop < tokens.size() && finiteVerb(tokens.get(stop));
        return verb && tokens.subList(1, stop).stream().anyMatch(reading -> reading.hasPosTagStartingWith("NN"));
    }

    private static boolean finiteVerb(AnalyzedTokenReadings reading) {
        return FINITE.stream().anyMatch(reading::hasPosTagStartingWith);
    }

    private static boolean nominal(AnalyzedTokenReadings reading) {
        return NOMINAL.stream().anyMatch(reading::hasPosTagStartingWith);
    }
}

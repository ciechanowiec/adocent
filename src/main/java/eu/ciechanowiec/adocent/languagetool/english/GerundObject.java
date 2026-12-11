package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The object of an opening gerund whose relative clause confuses the upstream agreement rule.
 *
 * <p>In {@code Correcting work that fails checks consumes time}, the opening word names an
 * activity, {@code work} is its object, and the relative clause and main clause each state a
 * predicate. Asking for {@code works} would turn that object into a verb.
 */
@UtilityClass
final class GerundObject {

    private static final String PATTERN = "MASS_AGREEMENT[1]";

    private static final int CLAUSES = 2;

    /**
     * Keeps agreement findings unless an opening gerund takes the matched noun as its object.
     *
     * @param match the upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !object(match);
    }

    private static boolean object(RuleMatch match) {
        List<AnalyzedTokenReadings> tokens = Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.hasPosTag("SENT_START"))
            .toList();
        List<AnalyzedTokenReadings> before = tokens.stream()
            .filter(token -> token.getEndPos() <= match.getFromPos()).toList();
        List<AnalyzedTokenReadings> after = tokens.stream()
            .filter(token -> token.getStartPos() >= match.getToPos()).toList();
        boolean opening = before.size() == 1 && before.getFirst().hasPosTag("VBG");
        boolean noun = tokens.stream().filter(token -> token.getStartPos() == match.getFromPos())
            .anyMatch(token -> token.hasPosTagStartingWith("NN"));
        return opening && noun && relative(after);
    }

    private static boolean relative(List<AnalyzedTokenReadings> after) {
        return !after.isEmpty() && after.getFirst().hasPosTag("WDT")
            && after.stream().filter(GerundObject::predicate).count() >= CLAUSES;
    }

    private static boolean predicate(AnalyzedTokenReadings token) {
        return token.hasPosTag("VBZ") && !token.hasPosTagStartingWith("NN");
    }
}

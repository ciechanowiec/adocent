package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.List;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A main clause opening after the comma that closes an introductory clause.
 *
 * <p>LanguageTool's {@code AGREEMENT_SENT_START} rule reads {@code When the primary fails} as a
 * determiner, an adjective and the plural noun {@code fails}, and then expects a plural verb after the
 * stretch between two commas. In {@code When the primary fails, the operator stops the loop,
 * reconfigures the instance, and restarts it}, the comma ends the introductory clause, and the
 * determiner after it opens the main clause's subject, a singular noun with its own third-person verb.
 * The matched verb continues that predicate rather than disagreeing with the apparent plural noun.
 *
 * <p>A comma followed by anything but such a subject and verb, as an appositive series or a relative
 * clause is, leaves the finding where it was found.
 */
@UtilityClass
final class MainClause {

    private static final String RULE = "AGREEMENT_SENT_START";

    private static final String COMMA = ",";

    private static final String THIRD_PERSON = "VBZ";

    private static final List<String> SINGULAR = List.of("NN", "NN:U", "NN:UN");

    private static final List<String> NOMINAL = List.of("NN", "JJ", "POS");

    /**
     * Keeps a match unless the matched verb continues a main clause with its own singular subject.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !continued(before(match));
    }

    private static List<AnalyzedTokenReadings> before(RuleMatch match) {
        return PatternTokens.of(match).stream()
            .filter(token -> token.getEndPos() <= match.getFromPosSentence())
            .toList();
    }

    /*
     * The clause after the comma that directly follows the apparent plural noun opens with a determiner,
     * and its subject is read from there.
     */
    private static boolean continued(List<AnalyzedTokenReadings> tokens) {
        List<AnalyzedTokenReadings> clause = IntStream.range(1, tokens.size())
            .filter(index -> tokens.get(index - 1).hasPosTag("NNS"))
            .filter(index -> COMMA.equals(tokens.get(index).getToken()))
            .mapToObj(index -> tokens.subList(index + 1, tokens.size()))
            .findFirst()
            .orElse(List.of());
        return clause.stream().findFirst().filter(opening -> opening.hasPosTag("DT")).isPresent() && subject(clause);
    }

    /*
     * The subject runs from the determiner to the first token carrying a third-person verb reading.
     */
    private static boolean subject(List<AnalyzedTokenReadings> clause) {
        return IntStream.range(1, clause.size())
            .filter(index -> clause.get(index).hasPosTag(THIRD_PERSON))
            .limit(1)
            .anyMatch(verb -> headed(clause.subList(1, verb)));
    }

    /*
     * Every token of the subject after its determiner is nominal, and the last of them heads it as a
     * singular noun.
     */
    private static boolean headed(List<AnalyzedTokenReadings> subject) {
        boolean nominal = subject.stream().allMatch(token -> NOMINAL.stream().anyMatch(token::hasPosTagStartingWith));
        return nominal && subject.stream()
            .reduce((_, last) -> last)
            .filter(head -> SINGULAR.stream().anyMatch(head::hasPosTag))
            .isPresent();
    }
}

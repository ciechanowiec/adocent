package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A plural {@code references} led by a noun modifier, read as a verb wanting {@code to} after it.
 *
 * <p>LanguageTool's second {@code ATD_VERBS_TO_COLLOCATION} pattern reads {@code references} as a
 * verb and asks for {@code to} before the base form after it. Its own antipattern already reads the
 * word as a plural noun subject when an adjective stands before it and a present plural verb follows,
 * as in {@code Astrological references appear in literature}. A noun modifier leaves the phrase just
 * as nominal, as in {@code character references retain their form}, and the verb {@code reference}
 * takes no infinitive, so the {@code to} the rule asks for would make no sentence of it either way.
 *
 * <p>The other words of the pattern do take an infinitive, so {@code Tom refused tell the officer}
 * keeps its finding, and so does the singular in {@code The character reference retain their form},
 * which agrees with no plural verb. A pronoun before {@code references}, as in
 * {@code He references retain the files}, introduces no noun phrase, and a base form with no present
 * plural reading, as in {@code The character references be checked}, agrees with no plural subject,
 * so both findings stand.
 */
@UtilityClass
final class CompoundSubject {

    private static final String PATTERN = "ATD_VERBS_TO_COLLOCATION[2]";

    /**
     * Keeps a match unless a noun modifier makes {@code references} the plural subject of the verb.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || !subject(match);
    }

    private static boolean subject(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        return agreeing(pattern) && before(match, pattern.getFirst()).filter(CompoundSubject::modifier).isPresent();
    }

    private static boolean agreeing(List<AnalyzedTokenReadings> pattern) {
        return pattern.size() == 2 && plural(pattern.getFirst()) && pattern.getLast().hasPosTag("VBP");
    }

    private static boolean plural(AnalyzedTokenReadings token) {
        return "references".equalsIgnoreCase(token.getToken()) && token.hasPosTag("NNS");
    }

    private static Optional<AnalyzedTokenReadings> before(RuleMatch match, AnalyzedTokenReadings first) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart())
            .filter(token -> token.getEndPos() <= first.getStartPos())
            .reduce((_, later) -> later);
    }

    /*
     * A common noun, singular or mass, modifies the plural head. A proper name is tagged NNP and
     * stands outside that reading.
     */
    private static boolean modifier(AnalyzedTokenReadings token) {
        boolean common = token.hasPosTag("NN") || token.hasPosTagStartingWith("NN:");
        return common && !token.hasPosTagStartingWith("NNP");
    }
}

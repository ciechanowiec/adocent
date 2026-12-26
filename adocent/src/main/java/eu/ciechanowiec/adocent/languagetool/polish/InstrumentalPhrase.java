package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * An instrumental noun phrase standing between the words of another nominal phrase.
 *
 * <p>A noun homograph can be read as an adjective of the following noun. Agreement within the
 * instrumental phrase and outside it establishes the two independent groups. An ambiguous
 * accusative object without that evidence retains its finding.
 */
@UtilityClass
final class InstrumentalPhrase {

    private static final String FEMININE = "NIEZGODNO_PRZYPADKW_PRZYMIOTNIKA_I_RZECZOWNIKA_RODZAJU_ESKIEGO[3]";

    private static final int TRIPLE = 3;

    /**
     * Keeps the finding unless its apparent adjective belongs to an instrumental noun phrase.
     *
     * @param match the upstream match in sentence coordinates
     * @return whether the match remains a finding
     * @throws IllegalStateException when the match carries no rule identity
     */
    static boolean keeps(RuleMatch match) {
        return switch (match.getRule().getFullId()) {
            case null -> throw new IllegalStateException("A LanguageTool match has no rule identity");
            case "TA_KSIAZKA[2]" -> !demonstrative(match);
            case FEMININE -> !intervening(match);
            case "ADJ_SUBST_ADJ_UNIFY[1]" -> !modifiedIntervening(match);
            default -> true;
        };
    }

    private static boolean demonstrative(RuleMatch match) {
        List<AnalyzedTokenReadings> words = PatternTokens.of(match);
        return words.size() == TRIPLE && instrumental(words.getFirst(), words.get(1))
            && independentNoun(match, words.getLast(), words.getFirst());
    }

    private static boolean intervening(RuleMatch match) {
        List<AnalyzedTokenReadings> words = PatternTokens.of(match);
        return words.size() == 2 && phrase(match, words);
    }

    private static boolean modifiedIntervening(RuleMatch match) {
        List<AnalyzedTokenReadings> words = MarkedTokens.of(match);
        return words.size() == TRIPLE && phrase(match, words) && agreeing(words.getLast(), words.get(1));
    }

    private static boolean phrase(RuleMatch match, List<AnalyzedTokenReadings> words) {
        return preceding(match, words.getFirst())
            .filter(determiner -> instrumental(determiner, words.getFirst()))
            .filter(determiner -> independentNoun(match, words.get(1), determiner)).isPresent();
    }

    private static boolean instrumental(AnalyzedTokenReadings modifier, AnalyzedTokenReadings noun) {
        return forms(modifier).filter(PolishForm::modifier).filter(form -> form.cases().contains("inst"))
            .anyMatch(
                left -> forms(noun).filter(PolishForm::noun).filter(form -> form.cases().contains("inst"))
                    .anyMatch(right -> PolishForm.agree(left, right))
            );
    }

    private static boolean independentNoun(
        RuleMatch match, AnalyzedTokenReadings noun, AnalyzedTokenReadings determiner
    ) {
        boolean outer = preceding(match, determiner).filter(modifier -> agreeing(modifier, noun)).isPresent();
        boolean subject = forms(noun).filter(PolishForm::noun).anyMatch(form -> form.cases().contains("nom"))
            && following(match, noun).filter(PolishPredicate::copula).isPresent();
        return outer || subject;
    }

    private static boolean agreeing(AnalyzedTokenReadings modifier, AnalyzedTokenReadings noun) {
        return forms(modifier).filter(PolishForm::modifier)
            .anyMatch(left -> forms(noun).filter(PolishForm::noun).anyMatch(right -> PolishForm.agree(left, right)));
    }

    private static Optional<AnalyzedTokenReadings> preceding(RuleMatch match, AnalyzedTokenReadings token) {
        return MarkedTokens.before(match, token).stream().reduce((_, later) -> later);
    }

    private static Optional<AnalyzedTokenReadings> following(RuleMatch match, AnalyzedTokenReadings token) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(following -> following.getStartPos() >= token.getEndPos())
            .dropWhile(following -> following.hasPosTagStartingWith("adv") || following.hasPosTagStartingWith("qub"))
            .findFirst();
    }

    private static Stream<PolishForm> forms(AnalyzedTokenReadings token) {
        return PolishForm.of(token.getToken()).stream();
    }
}

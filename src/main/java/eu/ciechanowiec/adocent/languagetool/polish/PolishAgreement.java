package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import java.util.List;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Dictionary agreement and independent nominal arguments hidden by an adjective reading.
 *
 * <p>A recipient in the dative can stand before an instrumental means phrase. An active participle
 * in the genitive can name a participant or possessor after a genitive noun. Those constructions
 * do not require the neighboring nouns to share number and gender.
 */
@UtilityClass
final class PolishAgreement {

    private static final int TRIPLE = 3;

    /**
     * Keeps a finding unless dictionary readings establish agreement or separate nominal roles.
     *
     * @param match the upstream match in sentence coordinates
     * @return whether the match remains a finding
     * @throws IllegalStateException when the match carries no rule identity
     */
    static boolean keeps(RuleMatch match) {
        return switch (match.getRule().getId()) {
            case null -> throw new IllegalStateException("A LanguageTool match has no rule identity");
            case "ADJ_SUBST_ADJ_UNIFY" -> !triple(match);
            case "SUBST_ADJ_UNIFY" -> !participant(match);
            default -> true;
        };
    }

    private static boolean triple(RuleMatch match) {
        List<AnalyzedTokenReadings> words = MarkedTokens.of(match);
        return words.size() == TRIPLE && (agreeing(words) || recipient(match, words));
    }

    private static boolean agreeing(List<AnalyzedTokenReadings> words) {
        return modifiers(words.getFirst()).anyMatch(
            left -> nouns(words.get(1)).anyMatch(
                noun -> modifiers(words.getLast()).anyMatch(right -> PolishForm.agree(left, noun, right))
            )
        );
    }

    private static boolean recipient(RuleMatch match, List<AnalyzedTokenReadings> words) {
        boolean dative = nouns(words.getFirst()).anyMatch(form -> form.cases().contains("dat"));
        boolean instrumental = nouns(words.get(1)).filter(form -> form.cases().contains("inst"))
            .anyMatch(noun -> modifiers(words.getLast()).anyMatch(modifier -> PolishForm.agree(noun, modifier)));
        return dative && instrumental && MarkedTokens.before(match, words.getFirst()).reversed().stream()
            .dropWhile(token -> token.hasPosTagStartingWith("adv")).findFirst()
            .filter(PolishPredicate::finite).filter(token -> !PolishPredicate.copula(token)).isPresent();
    }

    private static boolean participant(RuleMatch match) {
        List<AnalyzedTokenReadings> words = MarkedTokens.of(match);
        boolean pair = words.size() == 2;
        return pair && nouns(words.getFirst()).anyMatch(form -> form.cases().contains("gen"))
            && PolishForm.of(words.getLast().getToken()).stream()
                .filter(form -> "pact".equals(form.kind()))
                .anyMatch(form -> form.cases().contains("gen"));
    }

    private static Stream<PolishForm> nouns(AnalyzedTokenReadings token) {
        return PolishForm.of(token.getToken()).stream().filter(PolishForm::noun);
    }

    private static Stream<PolishForm> modifiers(AnalyzedTokenReadings token) {
        return PolishForm.of(token.getToken()).stream().filter(PolishForm::modifier);
    }
}

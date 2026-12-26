package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;

/**
 * A subject of the clause following a negated predicate.
 *
 * <p>Nominative and accusative forms often coincide. A nominative reading then needs a copula,
 * incompatible predicate inflections or a separate accusative object as supporting evidence.
 * A fronted object without that evidence remains outside this exception.
 */
@UtilityClass
final class PolishClauseSubject {

    private static final Set<String> BOUNDARIES = Set.of(",", ";", ".", "!", "?");

    private static final Pattern NOMINAL = Pattern.compile("(?:subst|ger|ppron(?:12|3)):(?:sg|pl):([^:]+):.*");

    private static final Pattern CASES = Pattern.compile("\\.");

    /**
     * Recognizes a separate subject and predicate within the following clause.
     *
     * @param left  the preceding negated predicate
     * @param after the tokens following the conjunction
     * @return whether a separate clause is established
     */
    static boolean independent(AnalyzedTokenReadings left, List<AnalyzedTokenReadings> after) {
        List<AnalyzedTokenReadings> clause = after.stream().takeWhile(token -> !boundary(token)).toList();
        return IntStream.range(0, clause.size()).filter(index -> PolishPredicate.finite(clause.get(index)))
            .findFirst().stream().anyMatch(index -> subject(left, clause, index));
    }

    private static boolean boundary(AnalyzedTokenReadings token) {
        return BOUNDARIES.contains(token.getToken()) || token.hasPosTagStartingWith("comp");
    }

    private static boolean subject(AnalyzedTokenReadings left, List<AnalyzedTokenReadings> clause, int verb) {
        AnalyzedTokenReadings predicate = clause.get(verb);
        List<AnalyzedTokenReadings> following = clause.subList(verb + 1, clause.size());
        boolean supported = PolishPredicate.copula(predicate)
            || PolishPredicate.differentSubjects(left, predicate)
            || object(following);
        boolean preceding = IntStream.range(0, verb)
            .filter(index -> beforePreposition(clause.subList(0, index)))
            .mapToObj(clause::get)
            .filter(token -> caseForm(token, "nom"))
            .anyMatch(token -> supported || unambiguous(token.getToken()));
        boolean inverted = PolishPredicate.copula(predicate)
            && following.stream().takeWhile(token -> !token.hasPosTagStartingWith("prep:"))
                .anyMatch(token -> caseForm(token, "nom"));
        return preceding || inverted;
    }

    private static boolean beforePreposition(List<AnalyzedTokenReadings> tokens) {
        return tokens.stream().noneMatch(token -> token.hasPosTagStartingWith("prep:"));
    }

    private static boolean object(List<AnalyzedTokenReadings> tokens) {
        return tokens.stream().takeWhile(token -> !token.hasPosTagStartingWith("prep:"))
            .filter(token -> !token.hasPosTagStartingWith("adv"))
            .anyMatch(token -> caseForm(token, "acc"));
    }

    private static boolean unambiguous(String word) {
        List<String> cases = new WordReadings(Language.POLISH).of(word).stream()
            .flatMap(reading -> cases(reading).stream()).toList();
        return !cases.isEmpty() && cases.stream().allMatch("nom"::equals);
    }

    private static boolean caseForm(AnalyzedTokenReadings token, String required) {
        return token.getReadings().stream().flatMap(reading -> cases(reading).stream()).anyMatch(required::equals);
    }

    private static List<String> cases(AnalyzedToken reading) {
        return Optional.ofNullable(reading.getPOSTag()).stream()
            .flatMap(tag -> NOMINAL.matcher(tag).results())
            .flatMap(found -> CASES.splitAsStream(found.group(1))).toList();
    }
}

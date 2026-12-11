package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;

/**
 * Finite Polish predicates and the subject features their inflections establish.
 */
@UtilityClass
final class PolishPredicate {

    private static final List<String> FINITE = List.of(
        "verb:fin:", "verb:praet:", "verb:pot:", "verb:bedzie:", "verb:imps:"
    );

    private static final List<String> GENDERED = List.of("verb:praet:", "verb:pot:");

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern VALUES = Pattern.compile("\\.");

    private static final Set<String> NUMBERS = Set.of("sg", "pl");

    private static final int NUMBER = 2;

    private static final int GENDER = 3;

    /**
     * Reads a finite verb without treating an unresolved noun homograph as a predicate.
     *
     * @param token the analyzed token
     * @return whether the token establishes a finite predicate
     */
    static boolean finite(AnalyzedTokenReadings token) {
        return FINITE.stream().anyMatch(token::hasPosTagStartingWith)
            && !token.hasPosTagStartingWith("subst:");
    }

    /**
     * Identifies the copula through its grammatical lemma.
     *
     * @param token the predicate token
     * @return whether the predicate is a finite form of the copula
     */
    static boolean copula(AnalyzedTokenReadings token) {
        return finite(token) && token.getReadings().stream().anyMatch(
            reading -> "być".equals(WordReadings.lemma(reading))
        );
    }

    /**
     * Finds a number or gender difference that requires separate subjects.
     *
     * @param left  the negated predicate
     * @param right the following predicate
     * @return whether their known subject features cannot agree
     */
    static boolean differentSubjects(AnalyzedTokenReadings left, AnalyzedTokenReadings right) {
        return disjoint(numbers(left), numbers(right))
            || disjoint(features(left, GENDERED, GENDER), features(right, GENDERED, GENDER));
    }

    private static Set<String> numbers(AnalyzedTokenReadings token) {
        return features(token, FINITE, NUMBER).stream().filter(NUMBERS::contains).collect(
            Collectors.toUnmodifiableSet()
        );
    }

    private static Set<String> features(AnalyzedTokenReadings token, Collection<String> prefixes, int index) {
        return token.getReadings().stream().flatMap(reading -> Optional.ofNullable(reading.getPOSTag()).stream())
            .filter(tag -> prefixes.stream().anyMatch(tag::startsWith))
            .map(tag -> FIELDS.splitAsStream(tag).toList())
            .filter(fields -> fields.size() > index)
            .flatMap(fields -> VALUES.splitAsStream(fields.get(index))).collect(Collectors.toUnmodifiableSet());
    }

    private static boolean disjoint(Collection<String> left, Collection<String> right) {
        return !left.isEmpty() && !right.isEmpty() && Collections.disjoint(left, right);
    }
}

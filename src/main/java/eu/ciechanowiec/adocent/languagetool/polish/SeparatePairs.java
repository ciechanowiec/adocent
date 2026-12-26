package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * Two separate pairs joined by the same {@code lub} or {@code oraz}.
 *
 * <p>LanguageTool's {@code BRAK_PRZECINKA_ANI} asks for a comma before a conjunction repeated within
 * one sentence, which Polish requires when the repetition joins three or more members of one series,
 * as in {@code czytać lub pisać lub rysować}. A sentence may instead hold two series of two members
 * each, as in {@code dane dostarczone lub wytworzone przez klienta podczas korzystania z usługi lub
 * aplikacji}, and neither of them takes a comma.
 *
 * <p>The members of one series are words of one kind, so the member after the first conjunction and
 * the member after the second share a part of speech and, for nouns and adjectives, a case. Where the
 * two share neither, they belong to different series, and the finding is left out. A preposition opens
 * a member that may stand beside a noun whose preposition is understood. An adjective followed by a
 * noun of its case opens that noun, and an adverb or a particle may open the word after it as well. A
 * word the dictionary does not know may be of any kind, so the finding stands. A conjunction directly
 * after a pair of two single nouns of one case joins a member holding that pair, and when a later
 * conjunction follows such a pair as well, the series of those members keeps its finding, as in {@code
 * do szkoły lub placówki lub powrotem ze szkoły lub placówki lub}. The paired
 * {@code albo}, {@code ani} and {@code czy} keep the finding, because each of them can open both
 * members of one pair.
 */
@UtilityClass
final class SeparatePairs {

    private static final String RULE = "BRAK_PRZECINKA_ANI[1]";

    private static final Set<String> CONJUNCTIONS = Set.of("lub", "oraz");

    private static final Set<String> NOUNS = Set.of(
        "subst", "ger", "depr", "ppron12", "ppron3", "siebie", "num", "numcol"
    );

    private static final Set<String> ADJECTIVES = Set.of("adj", "pact", "ppas");

    private static final Set<String> VERBS = Set.of(
        "verb", "fin", "inf", "praet", "impt", "imps", "pcon", "pant", "winien", "pred", "bedzie"
    );

    private static final Set<String> MODIFIERS = Set.of("adv", "qub");

    private static final String NOUN = "noun:";

    private static final String ADJECTIVE = "adjective:";

    private static final String VERB = "verb";

    private static final String PREPOSITION = "prep";

    private static final String ANY = "any";

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern VALUES = Pattern.compile("\\.");

    private static final int CASE = 2;

    private static final int TWO_CONJUNCTIONS = 2;

    private static final int NESTED = 3;

    /**
     * Keeps a match unless the two conjunctions open members of different kinds.
     *
     * @param match the upstream finding before source coordinates are restored
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getFullId()) || !separate(match);
    }

    private static boolean separate(RuleMatch match) {
        List<AnalyzedTokenReadings> pattern = PatternTokens.of(match);
        if (pattern.size() < TWO_CONJUNCTIONS) {
            return false;
        }
        AnalyzedTokenReadings first = pattern.getFirst();
        String conjunction = first.getToken().toLowerCase(Locale.ROOT);
        boolean paired = pattern.stream().filter(token -> conjunction.equalsIgnoreCase(token.getToken()))
            .count() == TWO_CONJUNCTIONS;
        Set<String> opened = member(MarkedTokens.after(match, first));
        Set<String> closed = member(MarkedTokens.after(match, pattern.getLast()));
        boolean repeated = CONJUNCTIONS.contains(conjunction) && paired;
        return repeated && !compatible(opened, closed) && !outerSeries(match, pattern);
    }

    /*
     * A conjunction that directly follows a pair of two single nouns of one case, as in "do szkoły lub
     * placówki lub powrotem", joins a member holding that pair. When a later conjunction of the
     * sentence follows such a pair as well, the outer conjunction repeats across a series of members,
     * each holding its own pair, and the comma is due.
     */
    private static boolean outerSeries(RuleMatch match, List<AnalyzedTokenReadings> pattern) {
        List<AnalyzedTokenReadings> tokens = new ArrayList<>(MarkedTokens.before(match, pattern.getFirst()));
        tokens.addAll(pattern);
        int closing = tokens.size() - 1;
        tokens.addAll(MarkedTokens.after(match, pattern.getLast()));
        String conjunction = pattern.getFirst().getToken();
        return pattern.size() == NESTED && closesPair(tokens, closing, conjunction)
            && IntStream.range(closing + 1, tokens.size()).anyMatch(later -> closesPair(tokens, later, conjunction));
    }

    private static boolean closesPair(List<AnalyzedTokenReadings> tokens, int at, String conjunction) {
        boolean placed = at >= NESTED && conjunction.equalsIgnoreCase(tokens.get(at).getToken())
            && conjunction.equalsIgnoreCase(tokens.get(at - 2).getToken());
        return placed && sameCase(tokens.get(at - NESTED), tokens.get(at - 1));
    }

    private static boolean sameCase(AnalyzedTokenReadings first, AnalyzedTokenReadings second) {
        Set<String> cases = kinds(second);
        return kinds(first).stream().filter(kind -> kind.startsWith(NOUN)).anyMatch(cases::contains);
    }

    /*
     * The kinds of the member a conjunction opens. A first word that may be an adverb or a particle
     * may also modify the word after it, so the member may be of that word's kind as well.
     */
    private static Set<String> member(List<AnalyzedTokenReadings> after) {
        if (after.isEmpty()) {
            return Set.of(ANY);
        }
        Set<String> kinds = new HashSet<>(kinds(after.getFirst()));
        List<AnalyzedTokenReadings> rest = after.subList(1, after.size());
        if (modifying(after.getFirst())) {
            kinds.addAll(member(rest));
        }
        Set<String> following = rest.stream().findFirst().map(SeparatePairs::kinds).orElse(Set.of());
        kinds.addAll(
            kinds.stream().filter(kind -> kind.startsWith(ADJECTIVE))
                .map(kind -> NOUN + kind.substring(ADJECTIVE.length()))
                .filter(following::contains)
                .toList()
        );
        return Set.copyOf(kinds);
    }

    private static boolean modifying(AnalyzedTokenReadings token) {
        return tags(token).stream().map(tag -> FIELDS.splitAsStream(tag).toList().getFirst())
            .anyMatch(MODIFIERS::contains);
    }

    private static Set<String> kinds(AnalyzedTokenReadings token) {
        Set<String> kinds = tags(token).stream().flatMap(tag -> kinds(FIELDS.splitAsStream(tag).toList()).stream())
            .collect(Collectors.toUnmodifiableSet());
        return kinds.isEmpty() ? Set.of(ANY) : kinds;
    }

    private static Set<String> kinds(List<String> fields) {
        String kind = fields.getFirst();
        String undeclined = VERBS.contains(kind) ? VERB : kind;
        return family(kind).map(family -> declined(family, fields)).orElseGet(() -> Set.of(undeclined));
    }

    private static Optional<String> family(String kind) {
        if (NOUNS.contains(kind)) {
            return Optional.of(NOUN);
        }
        return ADJECTIVES.contains(kind) ? Optional.of(ADJECTIVE) : Optional.empty();
    }

    private static Set<String> declined(String family, List<String> fields) {
        return fields.size() > CASE
            ? VALUES.splitAsStream(fields.get(CASE)).map(value -> family + value)
                .collect(Collectors.toUnmodifiableSet())
            : Set.of(ANY);
    }

    private static List<String> tags(AnalyzedTokenReadings token) {
        return token.getReadings().stream().flatMap(reading -> tag(reading).stream()).toList();
    }

    private static Optional<String> tag(AnalyzedToken reading) {
        return Optional.ofNullable(reading.getPOSTag()).filter(tag -> !tag.isBlank())
            .filter(tag -> !tag.startsWith("SENT_") && !"PARA_END".equals(tag));
    }

    private static boolean compatible(Set<String> left, Set<String> right) {
        return left.stream().anyMatch(kind -> right.stream().anyMatch(other -> compatible(kind, other)));
    }

    private static boolean compatible(String left, String right) {
        boolean same = left.equals(right);
        return same || covers(left, right) || covers(right, left);
    }

    /*
     * A word of unknown kind may stand for any member, and a preposition may open the member beside
     * a noun whose preposition is understood.
     */
    private static boolean covers(String kind, String other) {
        boolean understood = PREPOSITION.equals(kind) && other.startsWith(NOUN);
        return ANY.equals(kind) || understood;
    }
}

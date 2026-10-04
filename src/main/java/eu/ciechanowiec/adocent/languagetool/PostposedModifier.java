package eu.ciechanowiec.adocent.languagetool;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A Polish modifier that follows its own noun, read as the first of three words that must agree.
 *
 * <p>LanguageTool's {@code ADJ_SUBST_ADJ_UNIFY} expects an adjective, a noun and an adjective written
 * side by side to agree, as in {@code Sosna jest dużym drzewem iglastym}. Its own exception accepts an
 * adjective or participle that belongs to the noun before it, as in {@code dom pokryty płytami
 * dekoracyjnymi}, where the next noun and adjective form a phrase of their own. A comma between the noun
 * and its modifier, as in {@code adresu, poprzedzonego nazwą wyświetlaną}, escapes that exception. The
 * modifier is read as the preceding noun's when it agrees with that noun in number, case and gender and
 * the two words after it agree with each other.
 */
@UtilityClass
final class PostposedModifier {

    private static final String RULE = "ADJ_SUBST_ADJ_UNIFY";

    private static final Pattern FIELDS = Pattern.compile(":");

    private static final Pattern VALUES = Pattern.compile("\\.");

    private static final Set<String> MODIFIERS = Set.of("adj", "ppas", "pact");

    private static final String NOUN = "subst";

    private static final String COMMA = ",";

    private static final int WORDS = 3;

    private static final int NUMBER = 1;

    private static final int CASE = 2;

    private static final int GENDER = 3;

    /**
     * Keeps a match unless its first modifier belongs to the noun before it.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !postposed(match);
    }

    private static boolean postposed(RuleMatch match) {
        List<AnalyzedTokenReadings> words = marked(match);
        return words.size() == WORDS && agree(words.get(2), words.get(1))
            && preceding(match, words.getFirst()).filter(noun -> agree(words.getFirst(), noun)).isPresent();
    }

    /*
     * The pattern of the rule reaches the punctuation after the three words, so the words it marks are
     * read instead, moved into the sentence by the distance between the two places of the match.
     */
    private static List<AnalyzedTokenReadings> marked(RuleMatch match) {
        int offset = match.getFromPos() - match.getFromPosSentence();
        return sentence(match).filter(token -> token.getStartPos() >= match.getFromPos() - offset)
            .filter(token -> token.getEndPos() <= match.getToPos() - offset)
            .toList();
    }

    private static Stream<AnalyzedTokenReadings> sentence(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart());
    }

    private static Optional<AnalyzedTokenReadings> preceding(RuleMatch match, AnalyzedTokenReadings modifier) {
        List<AnalyzedTokenReadings> before = sentence(match)
            .filter(token -> token.getEndPos() <= modifier.getStartPos())
            .toList();
        int last = before.size() - 1;
        int noun = last >= 0 && COMMA.equals(before.get(last).getToken()) ? last - 1 : last;
        return noun >= 0 ? Optional.of(before.get(noun)) : Optional.empty();
    }

    private static boolean agree(AnalyzedTokenReadings modifier, AnalyzedTokenReadings noun) {
        return modifier.getReadings().stream().anyMatch(
            read -> noun.getReadings().stream().anyMatch(other -> agreeing(read, other))
        );
    }

    private static boolean agreeing(AnalyzedToken modifier, AnalyzedToken noun) {
        List<String> left = fields(modifier);
        List<String> right = fields(noun);
        return kinds(left, right) && features(left, right);
    }

    private static boolean kinds(List<String> left, List<String> right) {
        boolean complete = left.size() > GENDER && right.size() > GENDER;
        return complete && MODIFIERS.contains(left.getFirst()) && NOUN.equals(right.getFirst());
    }

    private static boolean features(List<String> left, List<String> right) {
        return shared(left, right, NUMBER) && shared(left, right, CASE) && shared(left, right, GENDER);
    }

    private static boolean shared(List<String> left, List<String> right, int field) {
        Set<String> values = values(left.get(field));
        return values(right.get(field)).stream().anyMatch(values::contains);
    }

    private static Set<String> values(String field) {
        return VALUES.splitAsStream(field).collect(Collectors.toUnmodifiableSet());
    }

    private static List<String> fields(AnalyzedToken token) {
        return Optional.ofNullable(token.getPOSTag()).map(tag -> FIELDS.splitAsStream(tag).toList()).orElse(List.of());
    }
}

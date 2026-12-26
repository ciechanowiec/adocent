package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * One item of a series read as the subject of the item written before it.
 *
 * <p>LanguageTool's {@code AGREEMENT_SENT_START} rule reads the opening of a clause for a subject
 * and a verb that disagree with each other. A sentence naming several parties writes them as a
 * series, and an item of that series carrying a mass noun such as {@code media} is read as a subject
 * the item after it has to agree with. Neither item is the subject of the other: both are items, and
 * the verb they share stands after the last of them.
 *
 * <p>The comma before the item and the conjunction closing the series are what prove it. An item no
 * comma introduces opens no series, and a series no conjunction closes is not one either, so a
 * genuine disagreement between a subject and its verb is left where it was found.
 */
@UtilityClass
final class CoordinatedSeries {

    private static final String RULE = "AGREEMENT_SENT_START";

    private static final Set<String> COORDINATION = Set.of("and", "or", "&");

    private static final String COMMA = ",";

    private static final List<String> PLURAL = List.of("NNS", "NNPS");

    /**
     * Keeps a match unless the matched word is one item of a coordinated series.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        boolean read = RULE.equals(match.getRule().getId());
        boolean item = plural(match) && listed(match) && joined(match);
        return !read || !item;
    }

    private static boolean plural(RuleMatch match) {
        return tokens(match)
            .filter(token -> token.getStartPos() >= match.getFromPos())
            .filter(token -> token.getEndPos() <= match.getToPos())
            .anyMatch(token -> PLURAL.stream().anyMatch(token::hasPosTagStartingWith));
    }

    /*
     * A comma stands directly before an item written inside a series, which is what tells such an
     * item from the subject opening a clause.
     */
    private static boolean listed(RuleMatch match) {
        return tokens(match)
            .filter(token -> token.getEndPos() <= match.getFromPos())
            .reduce((_, later) -> later)
            .filter(token -> COMMA.equals(token.getToken()))
            .isPresent();
    }

    private static boolean joined(RuleMatch match) {
        return tokens(match)
            .filter(token -> token.getStartPos() >= match.getToPos())
            .anyMatch(token -> COORDINATION.stream().anyMatch(word -> word.equalsIgnoreCase(token.getToken())));
    }

    private static Stream<AnalyzedTokenReadings> tokens(RuleMatch match) {
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()));
    }
}

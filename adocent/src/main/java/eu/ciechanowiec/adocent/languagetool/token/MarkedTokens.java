package eu.ciechanowiec.adocent.languagetool.token;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The tokens a match marks and the tokens written before them in its sentence.
 *
 * <p>A pattern can reach punctuation past the words it marks, so a filter reading the marked words
 * reads them by the marked span, moved into the sentence by the distance between the two places of the
 * match, as {@link PatternTokens} moves the pattern span.
 */
@UtilityClass
public final class MarkedTokens {

    /**
     * Gives the tokens the match marks.
     *
     * @param match the LanguageTool match
     * @return the marked tokens, in sentence order
     */
    public static List<AnalyzedTokenReadings> of(RuleMatch match) {
        int offset = match.getFromPos() - match.getFromPosSentence();
        return sentence(match).filter(token -> token.getStartPos() >= match.getFromPos() - offset)
            .filter(token -> token.getEndPos() <= match.getToPos() - offset)
            .toList();
    }

    /**
     * Gives the tokens of the sentence written before a token.
     *
     * @param match the LanguageTool match whose sentence is read
     * @param token the token the others stand before
     * @return the earlier tokens, in sentence order
     */
    public static List<AnalyzedTokenReadings> before(RuleMatch match, AnalyzedTokenReadings token) {
        return sentence(match).filter(earlier -> earlier.getEndPos() <= token.getStartPos()).toList();
    }

    /**
     * Gives the later tokens without crossing the sentence that owns the match.
     *
     * @param match the LanguageTool match whose sentence is read
     * @param token the token the others follow
     * @return the later tokens, in sentence order
     */
    public static List<AnalyzedTokenReadings> after(RuleMatch match, AnalyzedTokenReadings token) {
        return sentence(match).filter(later -> later.getStartPos() >= token.getEndPos()).toList();
    }

    private static Stream<AnalyzedTokenReadings> sentence(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart());
    }
}

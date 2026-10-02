package eu.ciechanowiec.adocent.languagetool;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The tokens a pattern rule read when it matched, from the first token of its pattern to the last.
 *
 * <p>A filter judging a match often has to read what the pattern took a token to be rather than only
 * the marked tokens it reports. The pattern span is given in the coordinates of the whole text the
 * engine checked, while a token knows its place in its own sentence, so the span is moved into the
 * sentence by the distance between the two places of the match before the tokens are read.
 */
@UtilityClass
final class PatternTokens {

    /**
     * Gives the tokens the pattern of a match covers.
     *
     * @param match the LanguageTool match
     * @return the tokens of its pattern, in sentence order, without the sentence-start token
     */
    static List<AnalyzedTokenReadings> of(RuleMatch match) {
        int offset = match.getFromPos() - match.getFromPosSentence();
        int from = match.getPatternFromPos() - offset;
        int until = match.getPatternToPos() - offset;
        return Optional.ofNullable(match.getSentence())
            .stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart())
            .filter(token -> token.getStartPos() >= from && token.getEndPos() <= until)
            .toList();
    }
}

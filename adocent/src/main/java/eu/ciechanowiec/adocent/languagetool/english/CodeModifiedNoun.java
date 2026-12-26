package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedSentence;
import org.languagetool.rules.RuleMatch;

/**
 * A noun modified by an adjective and a code span after the determiner {@code no}.
 *
 * <p>The upstream typo pattern stops at the opening backtick after {@code no dedicated}. Reading
 * through the complete code span to the noun establishes the determiner it mistook for an adverb.
 */
@UtilityClass
final class CodeModifiedNoun {

    private static final String RULE = "NOW[1]";

    private static final Pattern PHRASE = Pattern.compile("\\s+(\\p{L}+)\\s+`[^`\\r\\n]+`\\s+(\\p{L}[\\p{L}-]*)");

    private static final int MODIFIER = 1;

    private static final int NOUN = 2;

    /**
     * Keeps the typo unless a complete code modifier leads to an author-written noun.
     *
     * @param match the upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getFullId())
            || Optional.ofNullable(match.getSentence())
                .filter(sentence -> nominal(sentence, match.getToPos())).isEmpty();
    }

    private static boolean nominal(AnalyzedSentence sentence, int opening) {
        Matcher phrase = PHRASE.matcher(sentence.getText()).region(opening, sentence.getText().length());
        return phrase.lookingAt()
            && Arrays.stream(sentence.getTokensWithoutWhitespace())
                .filter(token -> token.getStartPos() == phrase.start(MODIFIER))
                .anyMatch(token -> token.hasPosTagStartingWith("JJ") || token.hasPosTag("VBN"))
            && Arrays.stream(sentence.getTokensWithoutWhitespace())
                .filter(token -> token.getStartPos() == phrase.start(NOUN))
                .anyMatch(token -> token.hasPosTagStartingWith("NN"));
    }
}

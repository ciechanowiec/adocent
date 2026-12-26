package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A relative clause whose antecedent may be a singular head before an {@code of} phrase.
 *
 * <p>The nearest plural noun need not govern the relative verb. In {@code a sequence of name steps
 * that addresses an item}, the clause can modify {@code sequence}. Chunk readings of the embedded
 * engine misclassify that whole phrase, so nominal token readings establish the bounded alternative
 * attachment. A plural head, punctuation or an intervening predicate supplies no such alternative.
 */
@UtilityClass
final class RelativeAttachment {

    private static final String THAT = "that";

    private static final List<String> MODIFIERS = List.of("NN", "NN:U", "NN:UN", "JJ", "DT", "PRP$", "VBG", "VBN");

    /**
     * Retains an agreement finding unless a singular antecedent remains possible.
     *
     * @param match the upstream finding
     * @return whether the finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !"NNS_THAT_AGREEMENT".equals(match.getRule().getId()) || !singularHead(before(match));
    }

    private static List<AnalyzedTokenReadings> before(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart() && token.getEndPos() <= match.getFromPosSentence())
            .toList();
    }

    private static boolean singularHead(List<AnalyzedTokenReadings> tokens) {
        int plural = tokens.size() - 2;
        if (plural < 2 || !THAT.equalsIgnoreCase(tokens.getLast().getToken())) {
            return false;
        }
        int boundary = IntStream.iterate(plural - 1, index -> index >= 0, index -> index - 1)
            .filter(index -> !modifier(tokens.get(index))).findFirst().orElse(-1);
        return boundary > 0 && "of".equalsIgnoreCase(tokens.get(boundary).getToken())
            && singular(tokens, boundary - 1);
    }

    private static boolean singular(List<AnalyzedTokenReadings> tokens, int index) {
        AnalyzedTokenReadings head = tokens.get(index);
        boolean noun = head.hasPosTag("NN") || head.hasPosTagStartingWith("NN:");
        boolean article = index > 0 && tokens.get(index - 1).getToken().matches("(?i)an?");
        return noun && (!head.hasPosTag("NNS") || article);
    }

    private static boolean modifier(AnalyzedTokenReadings token) {
        return MODIFIERS.stream().anyMatch(token::hasPosTag);
    }
}

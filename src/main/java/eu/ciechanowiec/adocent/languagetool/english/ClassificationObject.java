package eu.ciechanowiec.adocent.languagetool.english;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The determined object whose type, kind or sort a noun phrase names.
 *
 * <p>A definite or possessively determined classification head can describe an object's property:
 * {@code the resource type of a resource}. A bare nominal fragment can do the same. Its object's
 * article remains necessary under that reading. Indefinite, interrogative and quantified heads
 * retain the classification check, including {@code a type of a resource} and {@code what kind of a
 * person}. The filter establishes a possible relational reading, not the author's intended sense.
 */
@UtilityClass
final class ClassificationObject {

    private static final List<String> MODIFIERS = List.of("NN", "NN:U", "NN:UN", "JJ", "VBG", "VBN");

    /**
     * Retains the finding unless the classification head admits a relational reading.
     *
     * @param match the upstream finding
     * @return whether the article finding remains applicable
     */
    static boolean keeps(RuleMatch match) {
        return !"KIND_OF_A".equals(match.getRule().getId()) || !relational(before(match));
    }

    private static List<AnalyzedTokenReadings> before(RuleMatch match) {
        return Optional.ofNullable(match.getSentence()).stream()
            .flatMap(sentence -> Arrays.stream(sentence.getTokensWithoutWhitespace()))
            .filter(token -> !token.isSentenceStart() && token.getEndPos() <= match.getFromPosSentence())
            .toList();
    }

    private static boolean relational(List<AnalyzedTokenReadings> tokens) {
        int boundary = IntStream.iterate(tokens.size() - 1, index -> index >= 0, index -> index - 1)
            .filter(index -> !modifier(tokens.get(index))).findFirst().orElse(-1);
        return boundary < 0 || determined(tokens.get(boundary));
    }

    private static boolean determined(AnalyzedTokenReadings token) {
        return "the".equalsIgnoreCase(token.getToken()) || token.hasPosTagStartingWith("PRP$");
    }

    private static boolean modifier(AnalyzedTokenReadings token) {
        return MODIFIERS.stream().anyMatch(token::hasPosTag);
    }
}

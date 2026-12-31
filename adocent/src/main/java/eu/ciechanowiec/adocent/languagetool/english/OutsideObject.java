package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * An object that opens with {@code no outside} and names what the verb before it doesn't reach.
 *
 * <p>LanguageTool's third {@code NOW} pattern takes {@code no} before a preposition for a mistyped
 * {@code now}. The dictionary reads {@code outside} as an adjective and as a preposition, and the
 * second reading alone satisfies the pattern in {@code The application reaches no outside service}.
 * A verb that takes an object, directly before {@code no}, and a common noun, directly after
 * {@code outside}, establish the adjective.
 *
 * <p>A place follows the preposition in {@code We are no outside town}, where {@code now} was meant.
 * The finding therefore stays after a verb listed as taking no object, after a passive verb formed
 * with {@code be}, before a name, and before a singular noun such as {@code town} that English uses
 * without an article after the preposition. The tags don't tell whether any other verb takes an
 * object, so a typo such as {@code The value falls no outside range} passes.
 */
@UtilityClass
final class OutsideObject {

    private static final String PATTERN = "NOW[3]";

    private static final String OUTSIDE = "outside";

    private static final String BE = "be";

    private static final Set<String> OBJECTLESS = Set.of(
        BE, "arrive", "become", "come", "go", "live", "remain", "stay", "wait", "work"
    );

    private static final Set<String> PLACE = Set.of("campus", "church", "court", "prison", "school", "town");

    private static final List<String> COMMON_NOUN = List.of("NN", "NNS", "NN:U", "NN:UN");

    /**
     * Keeps a match unless {@code no outside} and a noun form the object of the verb before them.
     *
     * @param match the original upstream match
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !PATTERN.equals(match.getRule().getFullId()) || MarkedTokens.of(match).stream()
            .noneMatch(
                no -> governed(MarkedTokens.before(match, no).reversed()) && named(MarkedTokens.after(match, no))
            );
    }

    private static boolean named(List<AnalyzedTokenReadings> after) {
        return after.stream().limit(1).anyMatch(token -> OUTSIDE.equals(token.getToken()))
            && after.stream().skip(1).limit(1)
                .filter(token -> !PLACE.contains(token.getToken()))
                .anyMatch(token -> COMMON_NOUN.stream().anyMatch(token::hasPosTag));
    }

    /*
     * The tokens arrive latest first, so the first of them is the word directly before the phrase.
     */
    private static boolean governed(List<AnalyzedTokenReadings> before) {
        return before.stream().limit(1).anyMatch(OutsideObject::takingObject) && !passive(before);
    }

    private static boolean takingObject(AnalyzedTokenReadings token) {
        return token.getReadings().stream()
            .filter(reading -> WordReadings.tagged(reading, "VB"))
            .map(WordReadings::lemma)
            .anyMatch(lemma -> !OBJECTLESS.contains(lemma));
    }

    private static boolean passive(List<AnalyzedTokenReadings> before) {
        return before.stream().limit(1).anyMatch(token -> token.hasPosTag("VBN"))
            && before.stream().skip(1)
                .dropWhile(token -> token.hasPosTagStartingWith("RB"))
                .limit(1)
                .anyMatch(token -> token.hasLemma(BE));
    }
}

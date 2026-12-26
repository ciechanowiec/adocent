package eu.ciechanowiec.adocent.languagetool.english;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.MarkedTokens;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedToken;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * The verb of a subject that opens a sentence ending in a colon.
 *
 * <p>LanguageTool's {@code A_NNS} reads {@code A printed part shows:} as the article {@code A} before
 * the plural noun {@code shows}. A colon that ends the sentence leaves nothing after the verb, and the
 * disambiguation then drops the noun reading of {@code part}, so the upstream exception for a singular
 * noun followed by its verb, as in {@code a low rank needs}, no longer applies. A sentence ending in a
 * colon introduces what follows the colon, often a list whose items complete the sentence. A word that
 * can be a third-person verb is read as that verb when the colon follows it directly, a word the
 * dictionary reads as a singular noun stands before it, and no verb precedes the article.
 *
 * <p>A plural noun followed by more words, as in {@code A results shows the winners}, a plural noun
 * after an earlier verb, as in {@code Each report has a printed part lists:}, and a plural noun that
 * can't be a verb, as in {@code A printed part children:}, stay reported.
 */
@UtilityClass
final class IntroducingVerb {

    private static final String RULE = "A_NNS";

    /*
     * The article, the singular noun, and the verb, so the noun is never the article itself.
     */
    private static final int MARKED = 3;

    private static final String COLON = ":";

    private static final String THIRD_PERSON = "VBZ";

    private static final List<String> FINITE = List.of("VBD", "VBP", "VBZ", "MD");

    private static final String SINGULAR = "NN";

    private static final String SINGULAR_KIND = "NN:";

    private static final WordReadings DICTIONARY = new WordReadings(Language.ENGLISH);

    /**
     * Keeps a match unless the apparent plural noun is the verb of a subject that opens the sentence.
     *
     * @param match the LanguageTool match to judge
     * @return whether the match remains a finding
     */
    static boolean keeps(RuleMatch match) {
        return !RULE.equals(match.getRule().getId()) || !introducing(match);
    }

    private static boolean introducing(RuleMatch match) {
        List<AnalyzedTokenReadings> marked = MarkedTokens.of(match);
        if (marked.size() < MARKED) {
            return false;
        }
        AnalyzedTokenReadings verb = marked.getLast();
        return verb.hasPosTag(THIRD_PERSON) && singularNoun(marked.get(marked.size() - 2))
            && endsInColon(MarkedTokens.after(match, verb))
            && MarkedTokens.before(match, marked.getFirst()).stream().noneMatch(IntroducingVerb::finite);
    }

    /*
     * The colon is the last token of the sentence, so the verb has no object to take.
     */
    private static boolean endsInColon(List<AnalyzedTokenReadings> after) {
        return after.size() == 1 && COLON.equals(after.getFirst().getToken());
    }

    /*
     * The dictionary is asked rather than the sentence, because the disambiguation has already
     * removed the noun reading this filter looks for.
     */
    private static boolean singularNoun(AnalyzedTokenReadings token) {
        return DICTIONARY.of(token.getToken()).stream()
            .map(AnalyzedToken::getPOSTag)
            .flatMap(tag -> Optional.ofNullable(tag).stream())
            .anyMatch(tag -> SINGULAR.equals(tag) || tag.startsWith(SINGULAR_KIND));
    }

    private static boolean finite(AnalyzedTokenReadings token) {
        return FINITE.stream().anyMatch(token::hasPosTag);
    }
}

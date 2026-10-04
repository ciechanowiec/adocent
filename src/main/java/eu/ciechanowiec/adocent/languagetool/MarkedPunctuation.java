package eu.ciechanowiec.adocent.languagetool;

import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * Punctuation followed by the mark that closes the phrase it stands in.
 *
 * <p>LanguageTool reads a sentence with the marks an author opens and closes bold with, because only
 * the marks of italics are taken out before it reads. A comma ending a phrase written in bold is
 * therefore followed by the closing mark rather than by the space that follows the phrase, and the
 * rule about spacing after punctuation asks for a space that the sentence already has.
 *
 * <p>The mark is markup rather than wording, so a match reaching one objects to the markup around
 * the sentence rather than to the sentence. The same rule reading a comma between two words with no
 * space between them reaches no mark and is kept, which is the defect the rule exists to find.
 */
@UtilityClass
final class MarkedPunctuation {

    private static final List<String> RULES = List.of("COMMA_PARENTHESIS_WHITESPACE");

    private static final String MARKS = "*";

    /**
     * Keeps a match unless it reaches the mark that opens or closes bold.
     *
     * @param written the sentence as the sources hold it
     * @param match   the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    static boolean keeps(String written, RuleMatch match) {
        return !RULES.contains(match.getRule().getId()) || !marked(written, match);
    }

    private static boolean marked(String written, RuleMatch match) {
        return written.substring(
            Math.min(match.getFromPos(), written.length()),
            Math.min(match.getToPos(), written.length())
        ).chars().anyMatch(character -> MARKS.indexOf(character) >= 0);
    }
}

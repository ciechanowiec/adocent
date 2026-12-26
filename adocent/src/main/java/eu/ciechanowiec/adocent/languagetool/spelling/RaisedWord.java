package eu.ciechanowiec.adocent.languagetool.spelling;

import eu.ciechanowiec.adocent.document.wording.FormattingMarks;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * A word written with raised or lowered characters inside it.
 *
 * <p>A chemical formula such as {@code H~2~SO~4~} and a logo such as {@code L^A^T~E~X} are written
 * with superscript or subscript marks between their letters. The marks are taken out before the
 * engine reads, so the engine reads the letters as one word, and a formula or a logo is a word no
 * dictionary holds. A spelling objection lying wholly inside such a word therefore objects to the
 * notation rather than to a misspelling. Grammar, and the spelling of every other word, are read as
 * usual.
 */
@UtilityClass
public final class RaisedWord {

    private static final Pattern WORD = Pattern.compile("\\S+");

    /**
     * Keeps a match unless it is a spelling objection to a word with raised characters.
     *
     * @param written the sentence as the sources hold it
     * @param match   the LanguageTool match to judge, located on that sentence
     * @return whether the match remains a finding
     */
    public static boolean keeps(String written, RuleMatch match) {
        return !(match.getRule() instanceof SpellingCheckRule) || WORD.matcher(written)
            .results()
            .filter(word -> FormattingMarks.raised(word.group()).findAny().isPresent())
            .noneMatch(word -> covers(word, match));
    }

    private static boolean covers(MatchResult word, RuleMatch match) {
        return word.start() <= match.getFromPos() && match.getToPos() <= word.end();
    }
}

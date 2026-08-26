package eu.ciechanowiec.adocent.rule.readability;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The words a reader reads in one stretch of author-written wording.
 *
 * <p>A word is a run of letters of any alphabet. A figure, a version number and a token of a command
 * are not words a reader reads through, so they are not counted, and the letters of either supported
 * alphabet are, so one reading serves a document in either language.
 *
 * @param wording the author-written wording to read the words of
 */
record ProseWords(String wording) {

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    /**
     * Gives the words of the wording.
     *
     * @return the words, in the order they are written
     */
    List<String> all() {
        return WORD.matcher(this.wording()).results().map(MatchResult::group).toList();
    }

    /**
     * Counts the words of the wording.
     *
     * @return how many words the wording holds
     */
    long count() {
        return WORD.matcher(this.wording()).results().count();
    }
}

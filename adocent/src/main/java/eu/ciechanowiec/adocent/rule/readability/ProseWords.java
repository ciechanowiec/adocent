package eu.ciechanowiec.adocent.rule.readability;

import java.text.Normalizer;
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
 * <p>A word starts with a letter and keeps the combining marks that follow its letters, so a letter
 * written as a base letter and a separate accent stays inside its word rather than splitting it. Each
 * word is given in composed form, so a word reads the same however its accents were encoded.
 *
 * @param wording the author-written wording to read the words of
 */
record ProseWords(String wording) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}]*");

    /**
     * Gives the words of the wording.
     *
     * @return the words in composed form, in the order they are written
     */
    List<String> all() {
        return WORD.matcher(this.wording())
            .results()
            .map(MatchResult::group)
            .map(word -> Normalizer.normalize(word, Normalizer.Form.NFC))
            .toList();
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

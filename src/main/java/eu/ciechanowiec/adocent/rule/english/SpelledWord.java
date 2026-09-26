package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import java.util.Locale;
import java.util.regex.MatchResult;

/**
 * One occurrence of a word a document spells two ways, read as which of the spellings it is.
 *
 * <p>Both sides of a pair are written out in the corpus, so the spelling an occurrence stands for is
 * the word itself once its case has been set aside. Nothing has to be asked of the pair to learn it.
 *
 * @param line  the line of author-written wording the occurrence stands on
 * @param match the place on that line the occurrence covers
 */
record SpelledWord(WordedLine line, MatchResult match) {

    /**
     * Gives the occurrence as the document wrote it.
     *
     * @return the wording the match covers
     */
    String written() {
        return this.line().matched(this.match());
    }

    /**
     * Gives which of the two spellings the occurrence is.
     *
     * @return the wording the match covers, lowercased
     */
    String spelling() {
        return this.written().toLowerCase(Locale.ROOT);
    }

    /**
     * Raises a finding about this occurrence.
     *
     * @param message what the rule objects to
     * @return the finding, placed at the columns the occurrence covers
     */
    Finding found(String message) {
        return this.line().found(this.match(), message);
    }
}

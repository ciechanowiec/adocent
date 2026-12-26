package eu.ciechanowiec.adocent.rule.terminology;

import java.util.regex.MatchResult;

/**
 * One word of a use of a name the document defines at an anchor.
 *
 * @param written the letters of the word
 * @param start   the zero-based column the word starts at
 * @param end     the zero-based column after the word and an apostrophe with its ending
 * @param neutral whether the position of the word dictates its case
 */
record UseWord(String written, int start, int end, boolean neutral) {

    /**
     * Reads one word a line writes.
     *
     * @param found the word as the word pattern of a term found it
     * @param cut   the cutting of the line, which knows where the line dictates the case of a word
     * @return the word
     */
    static UseWord of(MatchResult found, TermCut cut) {
        return new UseWord(found.group(1), found.start(1), found.end(), cut.neutral(found.start(1)));
    }
}

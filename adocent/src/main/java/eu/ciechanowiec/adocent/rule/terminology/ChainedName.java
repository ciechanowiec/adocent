package eu.ciechanowiec.adocent.rule.terminology;

import java.util.List;
import java.util.regex.MatchResult;

/**
 * The words of one line, read for the longer names a capitalized form stands in.
 *
 * <p>A capitalized form next to another capitalized word within a sentence is part of a longer name,
 * as "E-mail" is part of "the E-mail Club", and a name keeps the spelling it was given. The word
 * before the form counts only where it does not open its line, sentence, list item or cell, because
 * a capital there belongs to the position.
 *
 * @param text   the line
 * @param chains the words of the line, in the order they are written
 */
record ChainedName(String text, List<MatchResult> chains) {

    private static final String SPACE = " ";

    /**
     * Copies the words so that the reading keeps the line it was given.
     */
    ChainedName {
        chains = List.copyOf(chains);
    }

    /**
     * Tells whether the form made of the given words stands outside every longer name.
     *
     * @param first the index of the first word of the form
     * @param last  the index of the last word of the form
     * @return whether the form is lowercase or has no capitalized neighbor in its sentence
     */
    boolean outside(int first, int last) {
        boolean capitalized = capital(this.chains().get(first));
        boolean neighbored = this.before(first) || this.after(last);
        return !capitalized || !neighbored;
    }

    /**
     * Tells whether one word follows another after a single space.
     *
     * @param text   the line
     * @param first  the earlier word
     * @param second the later word
     * @return whether only one space stands between the two words
     */
    static boolean adjacent(String text, MatchResult first, MatchResult second) {
        return SPACE.equals(text.substring(first.end(), second.start()));
    }

    private boolean before(int first) {
        if (first == 0) {
            return false;
        }
        MatchResult previous = this.chains().get(first - 1);
        boolean joined = adjacent(this.text(), previous, this.chains().get(first)) && capital(previous);
        return joined && TermRun.continues(this.text(), previous.start());
    }

    private boolean after(int last) {
        if (last + 1 >= this.chains().size()) {
            return false;
        }
        MatchResult next = this.chains().get(last + 1);
        return adjacent(this.text(), this.chains().get(last), next) && capital(next);
    }

    private static boolean capital(MatchResult chain) {
        return Character.isUpperCase(chain.group().codePointAt(0));
    }
}

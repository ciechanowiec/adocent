package eu.ciechanowiec.adocent.rule.terminology;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * One word of a multi-word term, as a line writes it.
 *
 * <p>The word keeps what the comparison of two occurrences reads: the dictionary form that decides
 * whether they are the same term, and the case, the joint before the word and the possessive marker
 * after it, which are what the author chose. A word at a position whose case the language dictates,
 * such as the start of a sentence or a heading written in title case, says nothing about the case of
 * the term, so its case is not compared.
 *
 * @param written the letters of the word, without the marker
 * @param start   the zero-based column the word starts at
 * @param end     the zero-based column after the word and its marker
 * @param lemma   the form the word is compared by
 * @param sense   what the dictionary says about the word
 * @param setting how the word sits in its line
 */
record TermWord(String written, int start, int end, String lemma, TermSense sense, TermSetting setting) {

    private static final Pattern PLURAL = Pattern.compile("(?<=\\p{Lu})s$");

    /**
     * Gives the same word compared by another form.
     *
     * @param base the form to compare the word by
     * @return the word with that form
     */
    TermWord comparedAs(String base) {
        return new TermWord(this.written(), this.start(), this.end(), base, this.sense(), this.setting());
    }

    /**
     * Gives the same word followed by a longer possessive marker.
     *
     * @param extended the marker
     * @param until    the zero-based column after the marker
     * @return the word with that marker
     */
    TermWord marked(String extended, int until) {
        TermSetting longer = new TermSetting(this.neutral(), this.joint(), extended);
        return new TermWord(this.written(), this.start(), until, this.lemma(), this.sense(), longer);
    }

    /**
     * Gives the same word joined to the previous word of its term.
     *
     * @param gap what joins the two words, a space or a hyphen
     * @return the joined word
     */
    TermWord joinedBy(String gap) {
        TermSetting joined = new TermSetting(this.neutral(), gap, this.marker());
        return new TermWord(this.written(), this.start(), this.end(), this.lemma(), this.sense(), joined);
    }

    /**
     * Tells whether the position of the word dictates its case.
     *
     * @return whether the case of the word is not the author's choice
     */
    boolean neutral() {
        return this.setting().neutral();
    }

    /**
     * Gives what joins the word to the previous word of its term.
     *
     * @return a space or a hyphen, empty for the first word
     */
    String joint() {
        return this.setting().joint();
    }

    /**
     * Gives the possessive marker after the word.
     *
     * @return the marker, empty when there is none
     */
    String marker() {
        return this.setting().marker();
    }

    /**
     * Gives the case the word is written in.
     *
     * @return {@code A} for a word in capitals, a plural ending such as that of {@code IDs} aside,
     *         {@code C} for a capitalized word and {@code l} otherwise
     */
    String shape() {
        return shape(this.written());
    }

    /**
     * Gives the case a word is written in.
     *
     * @param written the letters of the word
     * @return {@code A} for a word in capitals, a plural ending such as that of {@code IDs} aside,
     *         {@code C} for a capitalized word and {@code l} otherwise
     */
    static String shape(String written) {
        String letters = PLURAL.matcher(written).replaceFirst("");
        boolean capitals = letters.length() > 1 && letters.equals(letters.toUpperCase(Locale.ROOT));
        String initial = Character.isUpperCase(written.codePointAt(0)) ? "C" : "l";
        return capitals ? "A" : initial;
    }

    /**
     * Tells whether the dictionary knows the word.
     *
     * @return whether the dictionary gives the word any reading
     */
    boolean known() {
        return this.sense() != TermSense.UNKNOWN;
    }

    /**
     * Tells whether the dictionary reads the word as a common noun or adjective.
     *
     * @return whether the word has a nominal reading and no function reading
     */
    boolean common() {
        return this.sense() == TermSense.COMMON || this.sense() == TermSense.ACTION;
    }

    /**
     * Tells whether the dictionary reads the word as a common noun or adjective and never as a verb.
     *
     * @return whether the word can only name or describe
     */
    boolean nominal() {
        return this.sense() == TermSense.COMMON;
    }

    /**
     * Tells whether the word is capitalized as part of a name: by the author's choice, or as a word
     * the dictionary doesn't read as a common noun or adjective.
     *
     * @return whether the word reads as part of a name
     */
    boolean naming() {
        boolean chosen = !this.neutral() || !this.common();
        return this.capitalized() && chosen;
    }

    /**
     * Tells whether the word can open a name with the capital its position dictates: a capitalized
     * word whose case is not the author's choice and that the dictionary reads only as a noun or an
     * adjective.
     *
     * @return whether the word can be the first word of a name that opens a sentence
     */
    boolean opensName() {
        return this.capitalized() && this.neutral() && this.nominal();
    }

    /**
     * Tells whether the word starts with a capital letter.
     *
     * @return whether its first letter is uppercase
     */
    boolean capitalized() {
        return Character.isUpperCase(this.written().codePointAt(0));
    }
}

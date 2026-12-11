package eu.ciechanowiec.adocent.rule.source.search;

import java.text.Normalizer;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Source text and quotes brought to the form in which a quote is compared with its source.
 *
 * <p>Two writings of the same wording differ in characters a reader does not tell apart. A typographic
 * ligature joins two or three letters into one character, a soft hyphen marks where a word may be divided
 * and shows nothing unless it is, and a no-break space looks like any other space. A quote is typed with
 * the letters and the ordinary space, so a ligature reads as the letters it joins, a soft hyphen reads as
 * nothing, and every kind of space is whitespace.
 *
 * <p>A run of whitespace reads as one space, except at either end of the text, where it reads as nothing,
 * and between two characters of a script that writes no space between its words. Chinese and Japanese are
 * such scripts, so a line break between two of their characters is the layout's and reads as nothing.
 * Korean separates its words with spaces and keeps them.
 *
 * <p>Nothing here touches a superscript, which is still told apart from the same character on the
 * baseline.
 */
@UtilityClass
public final class ComparedText {

    /**
     * A run of whitespace of any kind, the no-break spaces included.
     */
    static final Pattern RUN = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final int LIGATURES_FIRST = 0xFB00;

    private static final int LIGATURES_LAST = 0xFB06;

    private static final int SOFT_HYPHEN = 0x00AD;

    private static final Set<Character.UnicodeScript> UNSPACED_SCRIPTS = Set.of(
        Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.BOPOMOFO
    );

    private static final Set<Character.UnicodeBlock> UNSPACED_BLOCKS = Set.of(
        Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION, Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
    );

    private static final String SPACE = " ";

    private static final String NOTHING = "";

    /**
     * Reads every ligature as the letters it joins and drops every soft hyphen.
     *
     * @param text the text as it was read or typed
     * @return the text with those characters folded
     */
    public static String folded(String text) {
        StringBuilder folded = new StringBuilder(text.length());
        text.codePoints().forEach(character -> fold(folded, character));
        return folded.toString();
    }

    /**
     * Collapses every run of whitespace in a text.
     *
     * @param text the text to collapse
     * @return the text with each run read as the separator it stands for
     */
    public static String collapsed(CharSequence text) {
        return RUN.matcher(text).replaceAll(run -> separator(text, run.start(), run.end()));
    }

    /**
     * Gives what a run of whitespace reads as.
     *
     * @param text  the text holding the run
     * @param start the offset the run starts at
     * @param end   the offset just after the run
     * @return one space, or nothing at either end of the text or between two characters of a script
     *         written without spaces
     */
    static String separator(CharSequence text, int start, int end) {
        if (start == 0 || end >= text.length()) {
            return NOTHING;
        }
        return unspaced(Character.codePointBefore(text, start)) && unspaced(Character.codePointAt(text, end))
            ? NOTHING : SPACE;
    }

    private static void fold(StringBuilder folded, int character) {
        if (character >= LIGATURES_FIRST && character <= LIGATURES_LAST) {
            folded.append(Normalizer.normalize(Character.toString(character), Normalizer.Form.NFKC));
        } else if (character != SOFT_HYPHEN) {
            folded.appendCodePoint(character);
        }
    }

    private static boolean unspaced(int character) {
        return UNSPACED_SCRIPTS.contains(Character.UnicodeScript.of(character))
            || Optional.ofNullable(Character.UnicodeBlock.of(character)).filter(UNSPACED_BLOCKS::contains).isPresent();
    }
}

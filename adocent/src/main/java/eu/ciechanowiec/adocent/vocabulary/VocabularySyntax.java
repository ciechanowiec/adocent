package eu.ciechanowiec.adocent.vocabulary;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * What a written vocabulary entry has to look like.
 *
 * <p>An entry is one word or an exact multiword name or article-and-name phrase, optionally opened
 * by a bracketed pair of characters that stands for the two cases its first letter may be written
 * in. One ordinary space separates the words of a phrase. A bracket anywhere but at the front, a
 * bracket holding other than two characters, any other whitespace, and an entry that spells no word
 * at all are each refused.
 */
@UtilityClass
public final class VocabularySyntax {

    /*
     * The optional group is the bracketed first letter, followed by the rest of the first word and
     * then by any further words. No word admits a bracket or whitespace, and exactly one ordinary
     * space stands between words.
     */
    private static final Pattern SHAPE = Pattern.compile(
        "(\\[[^\\[\\]\\s][^\\[\\]\\s]])?[^\\[\\]\\s]*(?: [^\\[\\]\\s]+)*"
    );

    /**
     * Says whether a written entry is a term.
     *
     * @param term the entry as written, with the surrounding whitespace already removed
     * @return whether the entry is one this syntax admits
     */
    public static boolean accepts(CharSequence term) {
        return SHAPE.matcher(term).matches()
            && term.codePoints().anyMatch(Character::isLetterOrDigit);
    }
}

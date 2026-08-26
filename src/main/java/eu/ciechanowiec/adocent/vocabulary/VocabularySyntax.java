package eu.ciechanowiec.adocent.vocabulary;

import java.util.regex.Pattern;

/**
 * What a written vocabulary entry has to look like.
 *
 * <p>An entry is one word, optionally opened by a bracketed pair of characters that stands for the
 * two cases its first letter may be written in. Nothing else about the line is a pattern: a bracket
 * anywhere but at the front, a bracket holding other than two characters, a space inside the word,
 * and an entry that spells no word at all are each refused, so a regular expression written into a
 * vocabulary file stops the run instead of silently matching nothing.
 */
public record VocabularySyntax() {

    /*
     * The optional group is the bracketed first letter, and the remainder is the rest of the word.
     * Neither part admits a bracket or a space, which is what makes every other bracket form and
     * every term holding whitespace fail to match rather than match partially.
     */
    private static final Pattern SHAPE = Pattern.compile(
        "(\\[[^\\[\\]\\s][^\\[\\]\\s]])?[^\\[\\]\\s]*"
    );

    /**
     * Says whether a written entry is a term.
     *
     * @param term the entry as written, with the surrounding whitespace already removed
     * @return whether the entry is one this syntax admits
     */
    public boolean accepts(CharSequence term) {
        return SHAPE.matcher(term).matches()
            && term.codePoints().anyMatch(Character::isLetterOrDigit);
    }
}

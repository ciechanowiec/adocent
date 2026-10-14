package eu.ciechanowiec.adocent.rule.convention;

import java.util.regex.Pattern;

/**
 * A closed set of characters a written calculation gives one role, such as its operators or the
 * marks that may open it.
 *
 * <p>The set is written as a character class, so that the typographic characters in it are written
 * as escapes rather than as the characters themselves.
 *
 * @param characters the character class matching one member of the set
 */
record SymbolSet(Pattern characters) {

    /**
     * Tells whether a character belongs to the set.
     *
     * @param character the character
     * @return whether the character class matches it
     */
    boolean holds(char character) {
        return this.characters().matcher(String.valueOf(character)).matches();
    }
}

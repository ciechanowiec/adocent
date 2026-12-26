package eu.ciechanowiec.adocent.lexicon;

import eu.ciechanowiec.adocent.facts.Language;

/**
 * The part-of-speech tag the bundled tagger gives a common or proper noun in one language.
 *
 * @param language the language whose tagset is read
 */
public record NounTag(Language language) {

    /**
     * Gives the prefix shared by every noun tag of the language, which a reading's tag starts with exactly when the
     * tagger reads the word as a noun.
     *
     * @return the noun tag prefix of the language's tagset
     */
    public String prefix() {
        return this.language() == Language.ENGLISH ? "NN" : "subst:";
    }
}

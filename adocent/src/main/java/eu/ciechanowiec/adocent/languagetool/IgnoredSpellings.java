package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The spellings a document accepts that its engines are told not to object to.
 *
 * <p>The spelling rule reads the words it was told to ignore two ways: a word equal to one of them
 * is ignored, and so is a word written in no mixed case whose lower-cased form equals one of them.
 * A word that holds an upper-case letter is therefore ignored only where it is written exactly, and
 * only such words are told, because the run accepts a spelling exactly as the vocabulary writes it
 * and reports every other case of it. An all-lowercase spelling is left to be read the way it was
 * read before, on the finding, where the exact comparison is made.
 *
 * <p>A multiword name is left out as well, because a name is accepted only where the complete
 * phrase is written, and a word of it written alone is not.
 *
 * @param language the language of the engines that are told
 * @param words    the spellings the engines are told
 */
public record IgnoredSpellings(Language language, Set<String> words) {

    private static final String SPACE = " ";

    /**
     * Keeps the words as an immutable value.
     */
    public IgnoredSpellings {
        words = Set.copyOf(words);
    }

    /**
     * Gives the spellings a document that accepts nothing of its own tells its engines.
     *
     * @param language the language of the engines
     * @return no spellings at all
     */
    public static IgnoredSpellings none(Language language) {
        return new IgnoredSpellings(language, Set.of());
    }

    /**
     * Reads the spellings a document tells its engines off what it accepts.
     *
     * @param language   the language of the engines
     * @param vocabulary the spellings the document declares as its own
     * @param expansions the acronyms the document expands
     * @return the single-word spellings that hold an upper-case letter, and every expanded acronym
     */
    public static IgnoredSpellings of(Language language, Vocabulary vocabulary, AcronymExpansions expansions) {
        Stream<String> spellings = vocabulary.accepted().stream()
            .filter(term -> !term.contains(SPACE))
            .filter(term -> term.chars().anyMatch(Character::isUpperCase));
        return new IgnoredSpellings(
            language,
            Stream.concat(spellings, expansions.terms().stream()).collect(Collectors.toUnmodifiableSet())
        );
    }

    /**
     * Says whether an engine told some spellings may read for the document that accepts these.
     *
     * @param told the spellings an engine was told
     * @return whether every spelling the engine was told is one of these, in this language
     */
    public boolean covers(IgnoredSpellings told) {
        return this.language() == told.language() && this.words.containsAll(told.words);
    }

    /**
     * Gives the spellings an engine told some spellings has yet to be told.
     *
     * @param told the spellings the engine was told
     * @return these spellings without the ones told
     */
    public Set<String> beyond(IgnoredSpellings told) {
        return this.words.stream()
            .filter(word -> !told.words.contains(word))
            .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public Set<String> words() {
        return Set.copyOf(this.words);
    }
}

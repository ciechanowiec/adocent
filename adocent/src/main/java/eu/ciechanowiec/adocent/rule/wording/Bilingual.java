package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.function.Function;

/**
 * One reading a rule keeps for each language, and the one it takes for a document.
 *
 * <p>A rule that applies to both languages reads a document with the words of its language. It
 * builds the reading of each language once, when the rule is loaded, and takes the one the document
 * language names.
 *
 * @param <T>     the kind of reading
 * @param english the reading of an English document
 * @param polish  the reading of a Polish document
 */
public record Bilingual<T>(T english, T polish) {

    /**
     * Builds the reading of each language.
     *
     * @param <T>   the kind of reading
     * @param built how the reading of one language is built
     * @return the readings of both languages
     */
    public static <T> Bilingual<T> of(Function<Language, T> built) {
        return new Bilingual<>(built.apply(Language.ENGLISH), built.apply(Language.POLISH));
    }

    /**
     * Takes the reading of the language a document is written in.
     *
     * @param parsed the document
     * @return the reading of its language
     */
    public T in(ParsedDocument parsed) {
        return parsed.document().language() == Language.POLISH ? this.polish() : this.english();
    }
}

package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.lexicon.EmbeddedVocabulary;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The vocabulary of one document, assembled from the components the specification names.
 *
 * <p>The embedded catalog supplies the shared groups and the groups of the document's language.
 * The project vocabulary adds its own terms using the same case and exact-name notation.
 * LanguageTool supplies the third component through its spelling dictionary.
 * No project setting selects or excludes an embedded group.
 *
 * @param language the language of the document
 * @param project  the path of the project vocabulary file
 */
public record VocabularyAssembly(Language language, Path project) {

    /**
     * Assembles the vocabulary of the document.
     *
     * @return the spellings the document's spelling rule accepts on top of LanguageTool's own
     */
    public Vocabulary assembled() {
        return new Vocabulary(
            Stream.concat(this.internal(), new VocabularyFile(this.project()).terms().stream())
                .flatMap(term -> term.forms().stream())
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    private Stream<VocabularyTerm> internal() {
        return new VocabularyText(
            "/reference/embedded-vocabulary.json",
            String.join("\n", new EmbeddedVocabulary(this.language()).entries())
        ).terms().stream();
    }

    /**
     * Gives the spellings of the internal vocabulary alone, for a caller that has no repository.
     *
     * @return the spellings the carried vocabulary files accept
     */
    public Set<String> embedded() {
        return this.internal()
            .flatMap(term -> term.forms().stream())
            .collect(Collectors.toUnmodifiableSet());
    }
}

package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedDirectory;
import eu.ciechanowiec.adocent.host.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The vocabulary of one document, assembled from the components the specification names.
 *
 * <p>Two of the three components are here. The internal vocabulary is every carried file that
 * applies, which is the language-neutral directory together with the directory of the document's
 * language, and the project vocabulary is the file the repository owns. The third component is the
 * LanguageTool vocabulary of the language, which needs no assembling because it is the dictionary
 * the spelling rule already checks against.
 *
 * <p>Every carried file under the two directories is loaded, always. A configuration file selects
 * no embedded vocabulary and excludes none, so what a document accepts does not vary with what a
 * repository configured.
 *
 * @param language the language of the document
 * @param project  the path of the project vocabulary file
 */
public record VocabularyAssembly(Language language, Path project) {

    private static final String CARRIED = "/embedded/vocabulary";

    private static final String NEUTRAL = "neutral";

    private static final String SUFFIX = ".txt";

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
        return Stream.of(NEUTRAL, this.language().label())
            .flatMap(VocabularyAssembly::carried)
            .flatMap(carried -> read(carried).stream());
    }

    private static Stream<CarriedResource> carried(String directory) {
        return new CarriedDirectory("%s/%s".formatted(CARRIED, directory)).files(SUFFIX).stream();
    }

    private static List<VocabularyTerm> read(CarriedResource carried) {
        return new VocabularyText(carried.path(), carried.text()).terms();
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

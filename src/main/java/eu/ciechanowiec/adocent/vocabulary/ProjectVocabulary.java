package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;

/**
 * The vocabulary one repository gives a document of one language.
 *
 * <p>The project vocabulary file sits at a fixed place inside the repository, and naming that place
 * here is what keeps a lint run from resolving it itself. The path passes project path safety like
 * every other path a run reads, so a repository whose {@code .adocent} directory is a symbolic link
 * out of the tree is refused rather than followed.
 *
 * @param repository the project repository the document belongs to
 * @param language   the language of the document
 */
public record ProjectVocabulary(ProjectRepository repository, Language language) {

    private static final String PATH = ".adocent/vocabulary.txt";

    /**
     * Assembles the vocabulary of a document of this repository.
     *
     * @return the spellings the document's spelling rule accepts on top of LanguageTool's own
     * @throws FailedRunException when the project vocabulary file cannot be read or writes a line
     *                            that is not a term
     */
    public Vocabulary assembled() {
        return new VocabularyAssembly(
            this.language(),
            this.repository().required(this.repository().root().resolve(PATH)).value()
        ).assembled();
    }
}

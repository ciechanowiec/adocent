package eu.ciechanowiec.adocent.vocabulary;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.stream.Collectors;

/**
 * The terms one repository declares in its own vocabulary file, without the carried ones.
 *
 * <p>The assembled vocabulary of a document answers what its spelling rule accepts, and the carried
 * files are most of that answer. A rule asking instead what this project declared about its own
 * subject reads only the file the repository wrote, because a term adocent carries so that it is
 * spelled one way was chosen to be spelled rather than to stand for something, and reading the two
 * as one answer would let a spelling entry settle a question nobody put to it.
 *
 * <p>The path of the file is named here rather than in each reader of it, so a lint run resolves it
 * nowhere itself. The path passes project path safety like every other path a run reads.
 *
 * @param repository the project repository the vocabulary file belongs to
 */
public record DeclaredVocabulary(ProjectRepository repository) {

    private static final String PATH = ".adocent/vocabulary.txt";

    /**
     * Gives the path of the project vocabulary file.
     *
     * @return the verified path the repository writes its own terms at
     * @throws FailedRunException when the path fails project path safety
     */
    public Path file() {
        return this.repository().required(this.repository().root().resolve(PATH)).value();
    }

    /**
     * Reads the terms the repository declares.
     *
     * @return the spellings of the project vocabulary file alone
     * @throws FailedRunException when the file is there and cannot be read, or writes a line that
     *                            is not a term
     */
    public Vocabulary declared() {
        return new Vocabulary(
            new VocabularyFile(this.file()).terms()
                .stream()
                .flatMap(term -> term.forms().stream())
                .collect(Collectors.toUnmodifiableSet())
        );
    }
}

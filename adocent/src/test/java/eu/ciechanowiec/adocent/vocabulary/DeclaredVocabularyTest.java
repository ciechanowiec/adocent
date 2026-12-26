package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a repository declares is the file it wrote and nothing the runtime carries beside it, so a
 * rule reading the declared vocabulary is answered by the project rather than by the vocabulary
 * files adocent ships for spelling.
 */
class DeclaredVocabularyTest {

    private static final String OWNED = "Morfologik";

    @Test
    void readsTheTermsTheProjectFileWrites(@TempDir Path workspace) {
        assertEquals(
            Set.of(OWNED), new DeclaredVocabulary(prepared(workspace)).declared().accepted()
        );
    }

    @Test
    void carriesNoneOfTheVocabularyTheRuntimeShips(@TempDir Path workspace) {
        ProjectRepository repository = prepared(workspace);
        String shipped = new VocabularyAssembly(
            Language.ENGLISH, new DeclaredVocabulary(repository).file()
        ).embedded().iterator().next();
        assertTrue(
            new ProjectVocabulary(repository, Language.ENGLISH).assembled().accepts(shipped)
        );
        assertFalse(new DeclaredVocabulary(repository).declared().accepts(shipped));
    }

    @Test
    void refusesARepositoryWithNoVocabularyFile(@TempDir Path workspace) {
        DeclaredVocabulary vocabulary = new DeclaredVocabulary(new ProjectRepository(workspace));
        assertThrows(FailedRunException.class, vocabulary::declared);
    }

    @Test
    @SneakyThrows
    void declaresNothingWhenTheVocabularyFileIsEmpty(@TempDir Path workspace) {
        DeclaredVocabulary vocabulary = new DeclaredVocabulary(prepared(workspace));
        Files.writeString(vocabulary.file(), "");
        assertEquals(Set.of(), vocabulary.declared().accepted());
    }

    @SneakyThrows
    private static ProjectRepository prepared(Path workspace) {
        Path owned = workspace.resolve(".adocent");
        Files.createDirectories(owned);
        Files.writeString(owned.resolve("vocabulary.txt"), "%s%n".formatted(OWNED));
        return new ProjectRepository(workspace);
    }
}

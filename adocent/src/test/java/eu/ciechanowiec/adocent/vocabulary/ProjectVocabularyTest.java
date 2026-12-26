package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectVocabularyTest {

    @Test
    void readsTheVocabularyTheRepositoryOwns(@TempDir Path workspace) {
        Vocabulary assembled = new ProjectVocabulary(
            prepared(workspace), Language.ENGLISH
        ).assembled();
        assertTrue(assembled.accepts("Morfologik"));
    }

    @Test
    void refusesARepositoryWithNoVocabularyFile(@TempDir Path workspace) {
        ProjectVocabulary vocabulary = new ProjectVocabulary(new ProjectRepository(workspace), Language.POLISH);
        assertThrows(FailedRunException.class, vocabulary::assembled);
    }

    @Test
    @SneakyThrows
    void addsNothingOfItsOwnWhenTheVocabularyFileIsEmpty(@TempDir Path workspace) {
        ProjectRepository repository = prepared(workspace);
        Files.writeString(new DeclaredVocabulary(repository).file(), "");
        Vocabulary assembled = new ProjectVocabulary(
            repository, Language.POLISH
        ).assembled();
        assertTrue(assembled.accepts("OSGi"));
        assertFalse(assembled.accepts("Morfologik"));
    }

    @SneakyThrows
    private static ProjectRepository prepared(Path workspace) {
        Path owned = workspace.resolve(".adocent");
        Files.createDirectories(owned);
        Files.writeString(owned.resolve("vocabulary.txt"), "Morfologik\n");
        return new ProjectRepository(workspace);
    }
}

package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VocabularyFileTest {

    private static final String NAME = "vocabulary.txt";

    @Test
    void readsTheTermsTheFileWrites(@TempDir Path workspace) {
        assertEquals(
            List.of(new VocabularyTerm("adocent")), new VocabularyFile(written(workspace)).terms()
        );
    }

    @Test
    void requiresTheFileAndExplainsHowToRestoreIt(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Path missing = workspace.resolve(NAME);
        FailedRunException failure = assertThrows(
            FailedRunException.class, new VocabularyFile(missing)::terms
        );
        assertEquals(
            ("The vocabulary file %s is missing. Restore it from version control. "
                + "Run 'adocent init' in %s to create an empty file instead").formatted(missing, workspace),
            failure.getMessage()
        );
    }

    @Test
    @SneakyThrows
    void addsNoTermWhenTheFileIsEmpty(@TempDir Path workspace) {
        Path empty = Files.createFile(workspace.resolve(NAME));
        assertEquals(List.of(), new VocabularyFile(empty).terms());
    }

    @Test
    void stopsTheRunWhenTheFileIsThereAndCannotBeRead(@TempDir Path workspace) {
        Path unreadable = directory(workspace);
        FailedRunException failure = assertThrows(
            FailedRunException.class, new VocabularyFile(unreadable)::terms
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(
            diagnostic.startsWith("The vocabulary file %s cannot be read: ".formatted(unreadable)), diagnostic
        );
    }

    @SneakyThrows
    private static Path written(Path workspace) {
        return Files.writeString(workspace.resolve(NAME), "adocent\n");
    }

    /*
     * A directory is readable and is not a text file, which is the shortest thing a file system
     * really holds that answers the existence question one way and the reading question the other.
     */
    @SneakyThrows
    private static Path directory(Path workspace) {
        return Files.createDirectory(workspace.resolve(NAME));
    }
}

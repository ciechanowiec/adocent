package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.synchronization.OriginalFile;
import eu.ciechanowiec.adocent.host.synchronization.SynchronizationBackup;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SynchronizationRollbackTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String ENGLISH = "README-guideline-writing.adoc";

    private static final String POLISH = "README-guideline-writing.pl.adoc";

    private static final String EDITED = "edited\n";

    /*
     * A nonempty directory at the staging path produces a real write failure after guidelines have
     * been synchronized. It also prevents staging cleanup from hiding the reason for that failure.
     */
    @ParameterizedTest
    @CsvSource({"en, " + ENGLISH + ", " + POLISH, "pl, " + POLISH + ", " + ENGLISH})
    @SneakyThrows
    void restoresRemovedAndReplacedFilesWhenTheIgnoreWriteFails(
        String language, String selected, String excluded,
        @TempDir Path root
    ) {
        new Initialization(root, ACCOUNT).performed();
        Files.writeString(root.resolve(ConfigurationFile.PATH), "guidelines: [" + language + "]\n");
        Files.writeString(root.resolve(selected), EDITED);
        Files.writeString(root.resolve(excluded), EDITED);
        Files.writeString(root.resolve(".gitignore"), EDITED);
        Path obstacle = root.resolve(".gitignore.adocent-tmp");
        Files.createDirectory(obstacle);
        Files.writeString(obstacle.resolve("keep.txt"), EDITED);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed()
        );
        assertInstanceOf(UncheckedIOException.class, failure.getCause());
        assertEquals(EDITED, Files.readString(root.resolve(selected)));
        assertEquals(EDITED, Files.readString(root.resolve(excluded)));
        assertEquals(EDITED, Files.readString(root.resolve(".gitignore")));
    }

    @Test
    @SneakyThrows
    void removesFilesCreatedBeforeALaterWriteFails(@TempDir Path root) {
        IsolatedAccount.repositoryAt(root);
        Path obstacle = root.resolve(".gitignore.adocent-tmp");
        Files.createDirectory(obstacle);
        Files.writeString(obstacle.resolve("keep.txt"), EDITED);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new Initialization(root, ACCOUNT).performed()
        );
        assertInstanceOf(UncheckedIOException.class, failure.getCause());
        assertFalse(Files.exists(root.resolve(ENGLISH)));
        assertFalse(Files.exists(root.resolve(".editorconfig")));
        assertFalse(Files.exists(root.resolve(ConfigurationFile.PATH)));
    }

    @Test
    @SneakyThrows
    void continuesRestoringOtherFilesWhenOneRestorationFails(@TempDir Path root) {
        ProjectRepository repository = new ProjectRepository(root);
        SafePath first = repository.required(root.resolve("first.txt"));
        SafePath second = repository.required(root.resolve("second.txt"));
        Files.writeString(first.value(), EDITED);
        Files.writeString(second.value(), EDITED);
        SynchronizationBackup backup = new SynchronizationBackup(
            repository, List.of(new OriginalFile(first), new OriginalFile(second))
        );
        Files.writeString(first.value(), "changed\n");
        Files.delete(second.value());
        Files.createDirectory(second.value());
        Files.writeString(second.value().resolve("keep.txt"), EDITED);
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> backup.applied(
                () -> {
                    throw new FailedRunException("synchronization failed");
                }
            )
        );
        assertEquals(EDITED, Files.readString(first.value()));
        assertEquals(1, failure.getSuppressed().length);
        assertTrue(Files.isDirectory(second.value()));
    }
}

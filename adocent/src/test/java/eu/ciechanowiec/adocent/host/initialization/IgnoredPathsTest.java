package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitReply;
import eu.ciechanowiec.adocent.host.HostAccount;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoreGuarantee;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoredPaths;
import eu.ciechanowiec.adocent.host.guarded.ignore.IgnoredPattern;
import eu.ciechanowiec.adocent.host.synchronization.Synchronization;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The guarantee is an effect Git reads, so every test here asks Git through a real repository rather
 * than comparing lines.
 */
class IgnoredPathsTest {

    private static final HostAccount ACCOUNT = IsolatedAccount.configured();

    private static final String FILE = ".gitignore";

    private static final String WRITTEN = IgnoreGuarantee.carried().written();

    private static final String PEM = "*.pem";

    private static final String ADOCENT = ".adocent";

    private static final int PATTERNS = 59;

    @Test
    @SneakyThrows
    void writesTheWholeGuaranteeWhereThereIsNoIgnoreFile(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(WRITTEN, Files.readString(workspace.resolve(FILE)));
        assertDoesNotThrow(() -> ignored(workspace).verified());
    }

    @Test
    @SneakyThrows
    void keepsAnIgnoreFileThatHasTheEffectInOtherWords(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        String own = WRITTEN.replace(".idea/*\n", ".idea/\n").replace("*.class\n", "**/*.class\n");
        Files.writeString(workspace.resolve(FILE), own);
        new Initialization(workspace, ACCOUNT).performed();
        assertEquals(own, Files.readString(workspace.resolve(FILE)));
    }

    @Test
    @SneakyThrows
    void appendsOnlyWhatTheIgnoreFileLacks(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        String own = WRITTEN.replace(PEM + "\n", "") + "local-notes/";
        Files.writeString(workspace.resolve(FILE), own);
        Synchronization synchronization = new Initialization(workspace, ACCOUNT).performed();
        assertEquals(
            own + "\n\n# Paths every adocent project ignores\n" + PEM + "\n", Files.readString(workspace.resolve(FILE))
        );
        assertTrue(
            synchronization.files().contains(
                new Synchronization.File(workspace.resolve(FILE), Synchronization.Change.UPDATED)
            )
        );
    }

    @Test
    @SneakyThrows
    void overridesALineOfTheRootFileThatReincludesAPath(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(FILE), WRITTEN + "!README.pdf\n");
        new Initialization(workspace, ACCOUNT).performed();
        assertTrue(
            Files.readString(workspace.resolve(FILE)).endsWith(
                "!README.pdf\n\n# Paths every adocent project ignores\nREADME*.pdf\n"
            )
        );
        assertDoesNotThrow(() -> ignored(workspace).verified());
    }

    @Test
    @SneakyThrows
    void countsNoPatternThatIgnoresAPathOnThisCloneAlone(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(FILE), WRITTEN.replace(PEM + "\n", ""));
        Files.writeString(workspace.resolve(".git/info/exclude"), PEM + "\n");
        assertEquals(
            List.of(PEM), ignored(workspace).unmet().stream().map(unmet -> unmet.pattern().pattern()).toList()
        );
    }

    @Test
    @SneakyThrows
    void tellsTheLintRunToInitializeWhenAPathIsTracked(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(FILE), WRITTEN.replace(PEM + "\n", ""));
        FailedRunException failure = assertThrows(FailedRunException.class, () -> ignored(workspace).verified());
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.contains("server.pem"), diagnostic);
        assertTrue(diagnostic.contains("Run 'adocent init'"), diagnostic);
    }

    @Test
    @SneakyThrows
    void refusesBeforeWritingWhenADeeperFileReincludesAPath(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.createDirectories(workspace.resolve(".idea"));
        Files.writeString(workspace.resolve(".idea/.gitignore"), "!workspace.xml\n");
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new Initialization(workspace, ACCOUNT).performed()
        );
        assertTrue(String.valueOf(failure.getMessage()).contains(".idea/.gitignore"));
        assertFalse(Files.exists(workspace.resolve(ADOCENT)));
        assertFalse(Files.exists(workspace.resolve(FILE)));
    }

    /*
     * Each probe stands for its pattern, so the pattern alone has to ignore it, and a probe that some
     * other pattern of the list ignores as well would still prove its own pattern by this reading.
     */
    @Test
    @SneakyThrows
    void ignoresEveryProbeByItsOwnPatternAlone(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        List<IgnoredPattern> patterns = IgnoreGuarantee.carried().patterns();
        String missed = patterns.stream()
            .filter(pattern -> !ignoredAlone(workspace, pattern))
            .map(IgnoredPattern::pattern)
            .collect(Collectors.joining(", "));
        assertEquals("", missed);
        assertEquals(PATTERNS, patterns.size());
    }

    @Test
    @SneakyThrows
    void ignoresNoProbeWithoutAPattern(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        assertEquals(IgnoreGuarantee.carried().patterns().size(), ignored(workspace).unmet().size());
    }

    @SneakyThrows
    private static boolean ignoredAlone(Path workspace, IgnoredPattern pattern) {
        Files.writeString(workspace.resolve(FILE), pattern.pattern() + "\n");
        GitReply reply = ACCOUNT.git().answer(
            workspace, List.of("check-ignore", "--no-index", "--quiet", "--", pattern.probe())
        );
        return reply.code() == 0;
    }

    private static IgnoredPaths ignored(Path workspace) {
        return new IgnoredPaths(new ProjectRepository(workspace), ACCOUNT.git());
    }
}

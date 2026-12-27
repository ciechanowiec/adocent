package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GitProgramTest {

    private static final String FAILURE = "Reading the revision failed";

    private static final int OBJECT_NAME_LENGTH = 40;

    private static final String DOCUMENT = "notes.adoc";

    private static final String IGNORING = "*.adoc\n";

    private static final int YES = 0;

    private static final int NO = 1;

    @Test
    void namesAMissingProgramAsGitUnavailable(@TempDir Path workspace) {
        GitProgram missing = new GitProgram("adocent-no-such-git", Map.of());
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> missing.verifiedAvailable(workspace)
        );
        assertTrue(String.valueOf(failure.getMessage()).contains("Install Git"));
    }

    @Test
    void reportsARefusalWithTheSentenceItWasGivenAndWhatGitSaid(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GitProgram git = IsolatedAccount.configured().git();
        FailedRunException failure = assertThrows(
            FailedRunException.class,
            () -> git.required(workspace, FAILURE, List.of("rev-parse", "--verify", "no-such-revision"))
        );
        String diagnostic = Optional.ofNullable(failure.getMessage()).orElse("");
        assertTrue(diagnostic.startsWith(FAILURE + ": "), diagnostic);
        assertTrue(diagnostic.contains("fatal"), diagnostic);
    }

    @Test
    void givesGitWhatItReadsOnStandardInput(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        GitReply reply = IsolatedAccount.configured().git()
            .answer(workspace, List.of("hash-object", "--stdin"), "adocent\n");
        assertEquals(0, reply.code());
        assertEquals(OBJECT_NAME_LENGTH, reply.output().strip().length());
    }

    /*
     * The account's own configuration names a user and an ignore file that ignores every document,
     * and the account's Git honours both, which is what makes the document run's answers mean anything.
     */
    @Test
    @SneakyThrows
    void answersADocumentRunWithoutTheConfigurationOfTheAccount(@TempDir Path workspace, @TempDir Path home) {
        IsolatedAccount.repositoryAt(workspace);
        Path excluded = Files.writeString(home.resolve("excluded"), IGNORING);
        Path configuration = Files.writeString(
            home.resolve(".gitconfig"), "[user]%n\tname = Account Name%n[core]%n\texcludesFile = %s%n".formatted(
                excluded
            )
        );
        GitProgram account = new GitProgram(
            Map.of("HOME", home.toString(), "GIT_CONFIG_GLOBAL", configuration.toString())
        );
        assertEquals(List.of(YES, YES), answers(account, workspace));
        assertEquals(List.of(NO, NO), answers(account.documentary(), workspace));
    }

    /*
     * An account keeps ignored paths and attributes in files Git reads by default, even with no
     * configuration file at all.
     */
    @Test
    @SneakyThrows
    void answersADocumentRunWithoutTheDefaultFilesOfTheAccount(@TempDir Path workspace, @TempDir Path home) {
        IsolatedAccount.repositoryAt(workspace);
        Path git = Files.createDirectories(home.resolve("git"));
        Files.writeString(git.resolve("ignore"), IGNORING);
        Files.writeString(git.resolve("attributes"), "*.adoc diff=never\n");
        GitProgram account = new GitProgram(
            Map.of("XDG_CONFIG_HOME", home.toString(), "GIT_CONFIG_GLOBAL", "/dev/null")
        );
        assertEquals(YES, ignored(account, workspace));
        assertTrue(attributed(account, workspace).endsWith("never"));
        assertEquals(NO, ignored(account.documentary(), workspace));
        assertTrue(attributed(account.documentary(), workspace).endsWith("unspecified"));
    }

    /*
     * The account's Git starts the planted program in both layouts, which is what makes the silence of the
     * document run mean anything.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @SneakyThrows
    void startsNoProgramTheRepositoryNames(boolean embedded, @TempDir Path workspace, @TempDir Path outside) {
        IsolatedAccount.repositoryAt(workspace);
        Path started = outside.resolve("started");
        Path planted = Files.writeString(outside.resolve("planted"), "#!/bin/sh%ntouch '%s'%n".formatted(started));
        Files.setPosixFilePermissions(planted, PosixFilePermissions.fromString("rwx------"));
        Path asked = embedded ? embeddedIn(workspace) : workspace;
        Files.writeString(
            embedded ? asked.resolve("config") : workspace.resolve(".git/config"),
            "[core]%n\trepositoryformatversion = 0%n\tbare = false%n\tworktree = %s%n\tfsmonitor = %s%n"
                .formatted(asked, planted)
        );
        GitProgram account = IsolatedAccount.configured().git();
        attributed(account, asked);
        assertTrue(Files.deleteIfExists(started));
        attributed(account.documentary(), asked);
        assertFalse(Files.exists(started));
    }

    /*
     * A repository can allow a transport that is a program or define one under a name of its own, the empty
     * one included, and older versions of Git reach for one when an object is missing. The account's Git
     * starts it here.
     */
    @ParameterizedTest
    @ValueSource(strings = {"ext::touch %s", "::address"})
    @SneakyThrows
    void startsNoProgramAsATransport(String address, @TempDir Path workspace, @TempDir Path outside) {
        IsolatedAccount.repositoryAt(workspace);
        GitProgram account = IsolatedAccount.configured().git();
        account.required(workspace, "Allowing the transport failed", List.of("config", "protocol.ext.allow", "always"));
        Path started = outside.resolve("started");
        Files.writeString(
            workspace.resolve(".git/config"), "[alias]%n\tremote- = \"!touch %s #\"%n".formatted(started),
            StandardOpenOption.APPEND
        );
        List<String> asking = List.of("ls-remote", address.formatted(started));
        account.answer(workspace, asking);
        assertTrue(Files.deleteIfExists(started));
        account.documentary().answer(workspace, asking);
        assertFalse(Files.exists(started));
    }

    /*
     * A directory laid out like the inside of a repository, which a commit can carry.
     */
    @SneakyThrows
    private static Path embeddedIn(Path workspace) {
        Path directory = Files.createDirectory(workspace.resolve("docs"));
        Files.createDirectory(directory.resolve("objects"));
        Files.createDirectory(directory.resolve("refs"));
        Files.writeString(directory.resolve("HEAD"), "ref: refs/heads/main\n");
        return directory;
    }

    @Test
    void keepsTheVariablesOfTheProgramItWasAskedOf() {
        GitProgram given = new GitProgram(Map.of("GIT_TRACE", "0", "GIT_CONFIG_GLOBAL", "elsewhere"));
        Map<String, String> environment = given.documentary().environment();
        assertEquals(
            List.of("0", "/dev/null"), List.of(environment.get("GIT_TRACE"), environment.get("GIT_CONFIG_GLOBAL"))
        );
    }

    private static List<Integer> answers(GitProgram git, Path workspace) {
        return List.of(
            ignored(git, workspace), git.answer(workspace, List.of("config", "--get", "user.name")).code()
        );
    }

    private static int ignored(GitProgram git, Path workspace) {
        return git.answer(workspace, List.of("check-ignore", "-q", DOCUMENT)).code();
    }

    private static String attributed(GitProgram git, Path workspace) {
        return git.answer(workspace, List.of("check-attr", "diff", "--", DOCUMENT)).output().strip();
    }
}

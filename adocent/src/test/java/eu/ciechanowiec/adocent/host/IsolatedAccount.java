package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;

/**
 * An account for tests that call Git, kept apart from the account of the person running them.
 *
 * <p>Git reads a global and a system configuration, and either can carry a signing key that asks for a
 * passphrase, a hook that rejects a commit, or a template that adds files to a new repository. A test
 * reads none of them: the global configuration is a file written here and the system one is switched
 * off. The home directory is a path no test works in, so the guard against creating a repository in the
 * home directory never stands in a test's way unless the test asks for it.
 */
@UtilityClass
public final class IsolatedAccount {

    private static final Path HOME = Path.of(System.getProperty("java.io.tmpdir"), "adocent-test-home");

    private static final Path CONFIGURED = written(
        "configured", """
            [user]
            \tname = adocent
            \temail = adocent@example.invalid
            [commit]
            \tgpgsign = false
            [init]
            \tdefaultBranch = main
            """
    );

    private static final Path ANONYMOUS = written(
        "anonymous", """
            [commit]
            \tgpgsign = false
            [init]
            \tdefaultBranch = main
            """
    );

    /**
     * Gives an account whose Git commits under a test identity.
     *
     * @return the account
     */
    public static HostAccount configured() {
        return new HostAccount(HOME, git(CONFIGURED));
    }

    /**
     * Gives an account whose Git has no identity configured.
     *
     * @return the account
     */
    public static HostAccount anonymous() {
        return new HostAccount(HOME, git(ANONYMOUS));
    }

    /**
     * Gives an account whose home directory is the given one.
     *
     * @param home the home directory of the account
     * @return the account, committing under a test identity
     */
    public static HostAccount homedAt(Path home) {
        return new HostAccount(home, git(CONFIGURED));
    }

    /**
     * Gives the variables that keep a Git process apart from the account running the tests.
     *
     * @return the variables
     */
    public static Map<String, String> environment() {
        return git(CONFIGURED).environment();
    }

    /**
     * Creates a real Git repository with no commit at the given directory.
     *
     * @param directory the directory that becomes the repository root
     */
    public static void repositoryAt(Path directory) {
        configured().git().required(directory, "Preparing the test repository failed", List.of("init", "--quiet"));
    }

    private static GitProgram git(Path configuration) {
        return new GitProgram(Map.of("GIT_CONFIG_GLOBAL", configuration.toString(), "GIT_CONFIG_NOSYSTEM", "1"));
    }

    private static Path written(String name, String content) {
        try {
            Path file = Files.createTempFile("adocent-git-" + name + "-", ".gitconfig");
            file.toFile().deleteOnExit();
            return Files.writeString(file, content);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}

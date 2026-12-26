package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;

/**
 * The account a run works for: its home directory and the Git it commits with.
 *
 * <p>Both are read from the process by default and stated outright by a test, so that a test never
 * creates a repository in the home directory of the person running it and never commits under their
 * identity, their signing key, or their hooks.
 *
 * @param home the home directory of the account
 * @param git  the Git the account calls
 */
public record HostAccount(Path home, GitProgram git) {

    /**
     * Reads the account the current process runs under.
     *
     * @return the home directory of the process and Git with the environment it inherited
     */
    public static HostAccount current() {
        return new HostAccount(Path.of(System.getProperty("user.home")), GitProgram.inherited());
    }
}

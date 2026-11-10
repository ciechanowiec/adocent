package eu.ciechanowiec.adocent.host;

import java.nio.file.Path;
import java.util.List;

/**
 * Git, told what to do with one test repository.
 *
 * <p>Every command runs under the isolated account, which gives it the identity and the settings a
 * commit needs and keeps the global and system configuration of the person running the tests away
 * from it, so a test repository is made the same way on every machine the tests run on. A command
 * that fails stops the test that gave it rather than leaving the repository in a state the test never
 * asked for.
 *
 * @param root the repository the commands are about
 */
public record GitCommand(Path root) {

    private static final String REFUSED = "The test repository could not be prepared";

    /**
     * Tells Git to do one thing with the repository.
     *
     * @param question the command and its arguments, after the repository
     */
    public void said(String... question) {
        IsolatedAccount.configured().git().required(this.root(), REFUSED, List.of(question));
    }
}

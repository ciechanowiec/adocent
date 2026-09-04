package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.SneakyThrows;

/**
 * Git, told what to do with one test repository.
 *
 * <p>Every command is given the identity and the settings a commit needs, so a test repository is
 * made the same way on every machine the tests run on, and a command that fails stops the test
 * that gave it rather than leaving the repository in a state the test never asked for.
 *
 * @param root the repository the commands are about
 */
record GitCommand(Path root) {

    /**
     * Tells Git to do one thing with the repository.
     *
     * @param question the command and its arguments, after the repository
     */
    @SneakyThrows
    void said(String... question) {
        List<String> arguments = new ArrayList<>(
            List.of(
                "git", "-C", this.root().toString(),
                "-c", "init.defaultBranch=main",
                "-c", "commit.gpgsign=false",
                "-c", "user.name=adocent",
                "-c", "user.email=adocent@example.invalid"
            )
        );
        arguments.addAll(List.of(question));
        Process run = new ProcessBuilder(arguments)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
        if (run.waitFor() != 0) {
            throw new IOException("The repository could not be made by %s".formatted(question[0]));
        }
    }
}

package eu.ciechanowiec.adocent.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.SneakyThrows;

/**
 * Real Git commands for command tests whose source checks depend on committed state.
 *
 * @param root the repository the command test owns
 */
record CommandGit(Path root) {

    /**
     * Runs a Git command with the test repository's own identity and without signing.
     *
     * @param arguments the Git operation and its arguments
     */
    @SneakyThrows
    void perform(String... arguments) {
        List<String> command = new ArrayList<>(
            List.of(
                "git", "-C", this.root().toString(), "-c", "commit.gpgsign=false",
                "-c", "user.name=adocent", "-c", "user.email=adocent@example.invalid"
            )
        );
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        if (process.waitFor() != 0) {
            throw new IllegalStateException("The command test repository could not be prepared");
        }
    }
}

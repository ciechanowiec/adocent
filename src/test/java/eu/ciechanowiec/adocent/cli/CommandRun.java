package eu.ciechanowiec.adocent.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

record CommandRun(Path workingDirectory) {

    private static final String GIT_MARKER = ".git";

    static CommandRun inRepositoryAt(Path directory) {
        try {
            Files.createDirectories(directory.resolve(GIT_MARKER));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return new CommandRun(directory);
    }

    CommandRun initialized() {
        this.perform("init");
        return this;
    }

    Path document(String name) {
        try {
            Path document = this.workingDirectory().resolve(name);
            Files.writeString(document, "= Title\n");
            return document;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    Outcome perform(String... arguments) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ConsoleStreams streams = new ConsoleStreams(
            new PrintStream(produced, true, StandardCharsets.UTF_8),
            new PrintStream(reported, true, StandardCharsets.UTF_8)
        );
        ExitCode code = new Adocent(streams, this.workingDirectory()).execute(arguments);
        return new Outcome(
            code,
            produced.toString(StandardCharsets.UTF_8),
            reported.toString(StandardCharsets.UTF_8)
        );
    }
}

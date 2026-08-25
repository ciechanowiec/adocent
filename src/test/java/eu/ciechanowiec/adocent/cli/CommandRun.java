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

    private static final String RULES = ".adocent/rules";

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String PLACEHOLDER = "nothing";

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
        return this.written(this.workingDirectory().resolve(name), "= Title\n");
    }

    void document(String name, CharSequence content) {
        this.written(this.workingDirectory().resolve(name), content);
    }

    void rule(String name, CharSequence source) {
        this.written(this.workingDirectory().resolve(RULES).resolve(name + ".java"), source);
    }

    void configured(CharSequence content) {
        this.written(this.workingDirectory().resolve(CONFIGURATION), content);
    }

    /*
     * A file whose text no test reads, written where a test needs something other than a rule to
     * stand in the rules directory.
     */
    void file(String relative) {
        this.written(this.workingDirectory().resolve(relative), PLACEHOLDER);
    }

    private Path written(Path target, CharSequence content) {
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content);
            return target;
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

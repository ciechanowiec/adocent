package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.host.JarVersion;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

record CommandRun(Path workingDirectory, ContainerBoundary boundary) {

    /*
     * Turns the required document fragment rules off, for a test whose document is a fragment of
     * AsciiDoc rather than a whole document. Those four rules read the document as a whole, so they
     * object to every such document, and their objection is not what such a test is about.
     */
    static final String FRAGMENT_RULES = """
          Structure.DocumentHeader: off
          Structure.HTMLPreamble: off
          Structure.AboutSection: off
          Structure.HTMLFooter: off
        """;

    private static final String GIT_MARKER = ".git";

    private static final String RULES = ".adocent/rules";

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    private static final String PLACEHOLDER = "nothing";

    private static final String TITLE = "= Title\n";

    /*
     * A test that performs a container command sits inside the runtime image, which is where such a
     * command is performed. Its copy of adocent carries no image reference, exactly as the copy the
     * image carries does not, so no test here asks for a Docker daemon.
     */
    private static final ContainerBoundary IN_IMAGE = new ContainerBoundary(
        new RuntimeImageReference("/container/no-such-reference.txt")
    );

    CommandRun(Path workingDirectory) {
        this(workingDirectory, IN_IMAGE);
    }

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
        return this.written(this.workingDirectory().resolve(name), TITLE);
    }

    void document(String name, CharSequence content) {
        this.written(this.workingDirectory().resolve(name), content);
    }

    void withoutFragmentRules() {
        this.configured("rules:\n" + FRAGMENT_RULES);
    }

    void rule(String name, CharSequence source) {
        this.written(this.workingDirectory().resolve(RULES).resolve(name + ".java"), source);
    }

    void configured(CharSequence content) {
        this.written(this.workingDirectory().resolve(CONFIGURATION), DECLARED + content);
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
            new PrintStream(reported, true, StandardCharsets.UTF_8),
            false
        );
        ExitCode code = new Adocent(streams, this.workingDirectory(), this.boundary())
            .execute(arguments);
        return new Outcome(
            code,
            produced.toString(StandardCharsets.UTF_8),
            reported.toString(StandardCharsets.UTF_8)
        );
    }
}

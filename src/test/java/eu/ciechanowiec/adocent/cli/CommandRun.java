package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One working directory, run against by the commands the way the command line runs them.
 *
 * @param workingDirectory the directory the commands are run in
 */
public record CommandRun(Path workingDirectory) {

    /*
     * Turns the required document fragment rules off, for a test whose document is a fragment of
     * AsciiDoc rather than a whole document. Those four rules read the document as a whole, so they
     * object to every such document, and their objection is not what such a test is about.
     */
    public static final String FRAGMENT_RULES = """
          Structure.DocumentHeader: off
          Structure.HTMLPreamble: off
          Structure.AboutSection: off
          Structure.HTMLFooter: off
        """;

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    /*
     * A configuration file declares the adocent it is written for, so the declaration is written here
     * rather than by every test. What a test writes is only the part that test is about.
     */
    private static final String DECLARED = "version: " + new JarVersion().reported() + "\n";

    private static final String PLACEHOLDER = "nothing";

    private static final String TITLE = "= Title\n";

    /**
     * Makes a directory a Git repository with no commit and gives a run over it.
     *
     * <p>The repository is created first, so that an initialization performed afterwards synchronizes
     * an existing repository rather than setting a new project up with a template of its own.
     *
     * @param directory the directory that becomes the repository root
     * @return the run over that repository
     */
    public static CommandRun inRepositoryAt(Path directory) {
        IsolatedAccount.repositoryAt(directory);
        return new CommandRun(directory);
    }

    /**
     * Initializes the working directory the way an author initializes a project.
     *
     * @return this run, over the initialized project
     */
    public CommandRun initialized() {
        this.perform("init");
        return this;
    }

    public Path document(String name) {
        return this.written(this.workingDirectory().resolve(name), TITLE);
    }

    public void document(String name, CharSequence content) {
        this.written(this.workingDirectory().resolve(name), content);
    }

    public void withoutFragmentRules() {
        this.configured("rules:\n" + FRAGMENT_RULES);
    }

    public void configured(CharSequence content) {
        this.written(this.workingDirectory().resolve(CONFIGURATION), DECLARED + content);
    }

    /*
     * A file whose text no test reads, written where a test needs something other than a rule to
     * stand in the rules directory.
     */
    public void file(String relative) {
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

    /**
     * Performs one command over the working directory, the way the command line performs it.
     *
     * @param arguments the command and its arguments, as the command line would pass them
     * @return the exit code of the run and everything it wrote
     */
    public Outcome perform(String... arguments) {
        return this.performed(false, arguments);
    }

    /**
     * Performs one command over the working directory with a person watching both streams, which is
     * the one run that draws its progress.
     *
     * @param arguments the command and its arguments, as the command line would pass them
     * @return the exit code of the run and everything it wrote
     */
    public Outcome performWatched(String... arguments) {
        return this.performed(true, arguments);
    }

    private Outcome performed(boolean watched, String... arguments) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ConsoleStreams streams = new ConsoleStreams(
            new PrintStream(produced, true, StandardCharsets.UTF_8),
            new PrintStream(reported, true, StandardCharsets.UTF_8),
            watched
        );
        ExitCode code = new Adocent(streams, this.workingDirectory(), IsolatedAccount.configured())
            .execute(arguments);
        return new Outcome(
            code,
            produced.toString(StandardCharsets.UTF_8),
            reported.toString(StandardCharsets.UTF_8)
        );
    }
}

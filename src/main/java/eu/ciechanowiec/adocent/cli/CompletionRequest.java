package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import picocli.AutoComplete;
import picocli.CommandLine;

/**
 * Write the shell completion script of the closed grammar.
 *
 * <p>The script is generated from the grammar a run parses its own argument vector with, rather than
 * written out beside it, so the names it completes are the names adocent accepts and no edit to the
 * grammar can leave the two disagreeing.
 */
public record CompletionRequest() implements CommandRequest {

    private static final String LABEL = "Writing the shell completion script";

    /*
     * The generated script offers option names only where the word being completed already starts
     * with a dash, and offers commands and paths everywhere else. A reader pressing the completion
     * key on an empty word is asking what may be written there, and the options may be written
     * there, so every branch that answers that question is made to answer with them too.
     */
    private static final String ANCHOR = "${IFS}";

    /*
     * The branch this is added to has set the field separator to a newline, which is what lets a
     * path carrying a space be offered as one candidate. The option names are separated by spaces
     * instead, so they are read in a shell of their own that separates on a space. Reading them
     * under the newline separator would offer the whole list as a single candidate.
     */
    private static final String ALSO_OPTIONS
        = "COMPREPLY+=( $(IFS=\" \"; compgen -W \"${flag_opts} ${arg_opts}\" -- \"${curr_word}\") )";

    private static final String NEWLINE = "\n";

    @Override
    public ExitCode performedIn(ProjectEnvironment environment) {
        environment.write(script());
        return ExitCode.COMPLETED;
    }

    /*
     * Package-private so that what the command writes is read by a test without a shell, since what
     * this is about is the script rather than the writing of it.
     */
    static String script() {
        return AutoComplete.bash(
            CommandGrammar.ROOT, new CommandLine(new CommandGrammar().specification())
        ).lines()
            .flatMap(CompletionRequest::offering)
            .collect(Collectors.joining(NEWLINE));
    }

    private static Stream<String> offering(String line) {
        return line.contains(ANCHOR)
            ? Stream.of(line, indentOf(line) + ALSO_OPTIONS)
            : Stream.of(line);
    }

    private static String indentOf(String line) {
        return line.substring(0, line.length() - line.stripLeading().length());
    }

    @Override
    public String description() {
        return CommandGrammar.COMPLETION;
    }

    @Override
    public String label() {
        return LABEL;
    }

    /**
     * Writes a script generated from the grammar the JAR carries, and so is asked nothing about the
     * project it was run in. The command works where no project exists at all.
     *
     * @param workingDirectory the directory the run was started in
     * @return always an empty result
     */
    @Override
    public Optional<ProjectRepository> project(Path workingDirectory) {
        return Optional.empty();
    }
}

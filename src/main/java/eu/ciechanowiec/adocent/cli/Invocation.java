package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.Optional;
import picocli.CommandLine.ParseResult;

/**
 * One reading of an argument vector that matched the closed grammar.
 *
 * <p>Reading an invocation resolves the arguments as well as naming them, so a command never receives
 * a path that adocent is not allowed to touch. The reading splits by whether the command names a
 * document, because that is exactly the split between the commands whose argument needs resolving and
 * the commands whose argument does not.
 *
 * @param workingDirectory the directory a relative path on the command line is resolved against
 */
record Invocation(Path workingDirectory) {

    static final String NO_COMMAND
        = "adocent accepts one of usage, init, lint, convert, watch, rules. "
            + "Run 'adocent --help'";

    CommandRequest of(ParseResult parsed) {
        ParseResult command = Optional.ofNullable(parsed.subcommand())
            .orElseThrow(() -> new FailedRunException(NO_COMMAND));
        return switch (command.commandSpec().name()) {
            case CommandGrammar.LINT, CommandGrammar.CONVERT, CommandGrammar.WATCH -> this.documents().of(command);
            default -> new PlainInvocation().of(command);
        };
    }

    private DocumentInvocation documents() {
        return new DocumentInvocation(new DocumentArgument(this.workingDirectory()));
    }
}

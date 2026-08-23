package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParseResult;

/*
 * The closed grammar cannot produce a command name that reading an invocation does not know, so these
 * two tests build a grammar that can, and prove the reading refuses rather than guesses.
 */
class InvocationTest {

    private static final String UNKNOWN = "publish";

    @Test
    void refusesACommandNameTheGrammarDoesNotKnow(@TempDir Path workspace) {
        CommandSpec root = named(CommandGrammar.ROOT);
        root.addSubcommand(UNKNOWN, named(UNKNOWN));
        ParseResult parsed = new CommandLine(root).parseArgs(UNKNOWN);
        Invocation invocation = new Invocation(workspace);
        assertThrows(FailedRunException.class, () -> invocation.of(parsed));
    }

    @Test
    void refusesARuleSubcommandTheGrammarDoesNotKnow(@TempDir Path workspace) {
        CommandSpec authoring = named(CommandGrammar.RULE);
        authoring.addSubcommand(UNKNOWN, named(UNKNOWN));
        CommandSpec root = named(CommandGrammar.ROOT);
        root.addSubcommand(CommandGrammar.RULE, authoring);
        ParseResult parsed = new CommandLine(root)
            .parseArgs(CommandGrammar.RULE, UNKNOWN);
        Invocation invocation = new Invocation(workspace);
        assertThrows(FailedRunException.class, () -> invocation.of(parsed));
    }

    private static CommandSpec named(String name) {
        return CommandSpec.create().name(name);
    }
}

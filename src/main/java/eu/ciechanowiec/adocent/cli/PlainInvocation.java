package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import picocli.CommandLine.ParseResult;

/**
 * The reading of a command that names no document.
 */
final class PlainInvocation {

    CommandRequest of(ParseResult command) {
        return switch (command.commandSpec().name()) {
            case CommandGrammar.INIT -> new InitRequest();
            case CommandGrammar.RULES -> new RulesRequest();
            case CommandGrammar.VERSION -> new VersionRequest();
            case CommandGrammar.COMPLETION -> new CompletionRequest();
            case CommandGrammar.RULE -> new RuleInvocation().of(command);
            default -> throw new FailedRunException(Invocation.NO_COMMAND);
        };
    }
}

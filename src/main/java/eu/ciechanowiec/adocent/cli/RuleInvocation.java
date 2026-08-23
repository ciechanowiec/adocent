package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;
import picocli.CommandLine.ParseResult;

/**
 * The reading of the rule authoring commands.
 */
final class RuleInvocation {

    private static final String NO_RULE_COMMAND = "adocent rule accepts one of api, create";

    CommandRequest of(ParseResult command) {
        ParseResult authoring = Optional.ofNullable(command.subcommand())
            .orElseThrow(() -> new FailedRunException(NO_RULE_COMMAND));
        return switch (authoring.commandSpec().name()) {
            case CommandGrammar.API -> new RuleApiRequest();
            case CommandGrammar.CREATE ->
                new RuleCreateRequest(authoring.matchedPositionalValue(0, ""));
            default -> throw new FailedRunException(NO_RULE_COMMAND);
        };
    }
}

package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.SafePath;
import java.util.List;
import picocli.CommandLine.ParseResult;

/**
 * The reading of a command that names a document.
 *
 * <p>These are the commands whose argument passes the path boundaries before the request exists,
 * which is why they are read apart from the commands that name no document.
 *
 * @param documents the resolution the written document path goes through
 */
record DocumentInvocation(DocumentArgument documents) {

    CommandRequest of(ParseResult command) {
        SafePath document = this.documents().resolved(command.matchedPositionalValue(0, ""));
        return switch (command.commandSpec().name()) {
            case CommandGrammar.CONVERT -> this.conversion(command, document);
            case CommandGrammar.WATCH -> WatchRequest.of(document, this.documents().shown());
            default -> new LintRequest(document, CommandGrammar.json(command), this.documents().shown());
        };
    }

    private ConvertRequest conversion(ParseResult command, SafePath document) {
        return ConvertRequest.of(
            document,
            command.matchedOptionValue(CommandGrammar.FORMAT_OPTION, List.of()),
            this.documents().shown()
        );
    }
}

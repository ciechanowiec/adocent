package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.convert.OutputFormat;
import eu.ciechanowiec.adocent.convert.OutputPlacement;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.SafePath;
import java.nio.file.Path;
import java.util.Collection;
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
        List<String> formats = command.matchedOptionValue(CommandGrammar.FORMAT_OPTION, List.of());
        OutputPlacement placement = command.hasMatchedOption(CommandGrammar.OUTPUT_DIRECTORY_OPTION)
            ? this.below(command.matchedOptionValue(CommandGrammar.OUTPUT_DIRECTORY_OPTION, ""), document, formats)
            : OutputPlacement.beside();
        return ConvertRequest.of(document, formats, placement, this.documents().shown());
    }

    /*
     * The folders of the output are those between the directory the command runs in and the document. A
     * document outside that directory has none, and its file could replace the one of another document.
     */
    private OutputPlacement below(String directory, SafePath document, Collection<String> formats) {
        if (directory.isBlank()) {
            throw new FailedRunException("%s names no directory".formatted(CommandGrammar.OUTPUT_DIRECTORY_OPTION));
        }
        if (formats.contains(OutputFormat.HTML.label())) {
            throw new FailedRunException(
                "An html file names the images beside the document, so it cannot be written to %s".formatted(directory)
            );
        }
        Path origin = this.documents().absolute("");
        if (!document.value().startsWith(origin)) {
            throw new FailedRunException(
                ("%s lies outside %s, from which the folders in the output directory are counted, "
                    + "so it cannot be written to %s").formatted(document.value(), origin, directory)
            );
        }
        return OutputPlacement.below(this.documents().absolute(directory), origin);
    }
}

package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParseResult;
import tools.jackson.databind.JsonNode;

/**
 * The closed command grammar, read from the usage catalog included by the manual.
 *
 * <p>The catalog supplies syntax and help. Command execution remains in the dispatcher, so adding
 * metadata cannot install an executable command.
 */
public final class CommandGrammar {

    /**
     * The name of the command that previews a document as it changes.
     */
    public static final String WATCH = "watch";

    /**
     * The option that asks a command for its answer as JSON.
     */
    public static final String JSON_OPTION = "--json";

    static final String ROOT = "adocent";

    static final String USAGE = "usage";

    static final String INIT = "init";

    static final String LINT = "lint";

    static final String CONVERT = "convert";

    static final String RULES = "rules";

    static final String COMPLETION = "completion";

    static final String FORMAT_OPTION = "--to";

    static final String OUTPUT_DIRECTORY_OPTION = "--output-directory";

    private static final String DOCUMENT = "document";

    private static final JsonNode CATALOG = new CarriedJson("commands").parsed();

    CommandSpec specification() {
        CommandSpec root = command(CATALOG.get("root"));
        root.versionProvider(new ReportedVersion());
        CATALOG.get("commands").valueStream().forEach(
            entry -> root.addSubcommand(entry.get("name").asString(), command(entry))
        );
        return root;
    }

    private static CommandSpec command(JsonNode entry) {
        CommandSpec specification = CommandSpec.create().name(entry.get("name").asString());
        specification.usageMessage()
            .description(entry.get("description").asString())
            .autoWidth(true)
            .hidden(entry.get("hidden").asBoolean())
            .footer("", "Example:", "  " + entry.get("example").asString());
        entry.get("options").valueStream().forEach(
            option -> specification.addOption(
                new CommandOptions(CATALOG.get("options").get(option.asString())).option()
            )
        );
        if (entry.get(DOCUMENT).asBoolean()) {
            specification.addPositional(new CommandOptions(CATALOG.get(DOCUMENT)).document());
        }
        return specification;
    }

    /**
     * Reads whether the invocation requests machine-readable output.
     *
     * @param command the parsed argument vector
     * @return whether the JSON option was present
     */
    static boolean json(ParseResult command) {
        return command.matchedOptionValue(JSON_OPTION, Boolean.FALSE);
    }
}

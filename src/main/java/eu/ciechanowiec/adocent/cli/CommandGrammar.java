package eu.ciechanowiec.adocent.cli;

import java.util.List;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Model.PositionalParamSpec;

/**
 * The closed grammar of the public commands.
 *
 * <p>The grammar names every invocation adocent accepts and nothing else, so an argument vector that
 * does not match it stops the run rather than being interpreted generously. Every public command
 * carries the help option, which reports the usage of that command without running it.
 */
final class CommandGrammar {

    static final String ROOT = "adocent";

    static final String INIT = "init";

    static final String LINT = "lint";

    static final String CONVERT = "convert";

    static final String RULES = "rules";

    static final String RULE = "rule";

    static final String API = "api";

    static final String CREATE = "create";

    static final String VERSION = "version";

    static final String FORMAT_OPTION = "--to";

    private static final String HELP_OPTION = "--help";

    private static final String DOCUMENT_LABEL = "<path>";

    CommandSpec specification() {
        CommandSpec root = this.command(
            ROOT, "Utilitarian documentation toolkit for AsciiDoc."
        );
        root.addSubcommand(
            INIT, this.command(INIT, "Synchronize the project files.")
        );
        root.addSubcommand(
            LINT, this.documentCommand(
                LINT, "Run the effective registry over one document."
            )
        );
        root.addSubcommand(CONVERT, this.convertCommand());
        root.addSubcommand(
            RULES, this.command(
                RULES, "Write the complete effective registry."
            )
        );
        root.addSubcommand(RULE, this.ruleCommand());
        root.addSubcommand(
            VERSION, this.command(
                VERSION, "Write the version and the matching runtime image reference."
            )
        );
        return root;
    }

    private CommandSpec command(String name, String description) {
        CommandSpec specification = CommandSpec.create().name(name);
        specification.usageMessage().description(description);
        specification.addOption(helpOption());
        return specification;
    }

    private CommandSpec documentCommand(String name, String description) {
        CommandSpec specification = this.command(name, description);
        specification.addPositional(documentParameter());
        return specification;
    }

    private CommandSpec convertCommand() {
        CommandSpec specification = this.documentCommand(
            CONVERT, "Convert one document into every requested output format."
        );
        specification.addOption(formatOption());
        return specification;
    }

    private CommandSpec ruleCommand() {
        CommandSpec specification = this.command(
            RULE, "Author a custom rule of this project repository."
        );
        specification.addSubcommand(
            API, this.command(
                API, "Write the custom rule API and one complete example."
            )
        );
        CommandSpec create = this.command(
            CREATE, "Create a custom rule carrying placeholder behavior."
        );
        create.addPositional(
            parameter("<RuleName>", "PascalCase name the custom rule takes.")
        );
        specification.addSubcommand(CREATE, create);
        return specification;
    }

    private static OptionSpec helpOption() {
        return OptionSpec.builder(HELP_OPTION)
            .usageHelp(true)
            .description("Show this help message and exit.")
            .build();
    }

    private static OptionSpec formatOption() {
        return OptionSpec.builder(FORMAT_OPTION)
            .type(List.class)
            .auxiliaryTypes(String.class)
            .paramLabel("<format>")
            .required(true)
            .description("Output format to produce: html, pdf or docx. Repeat for several formats.")
            .build();
    }

    private static PositionalParamSpec documentParameter() {
        return parameter(
            DOCUMENT_LABEL, "Path of the AsciiDoc document, ending in .adoc."
        );
    }

    private static PositionalParamSpec parameter(String label, String description) {
        return PositionalParamSpec.builder()
            .index("0")
            .paramLabel(label)
            .type(String.class)
            .arity("1")
            .required(true)
            .description(description)
            .build();
    }
}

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
 * carries the help option, which reports the usage of that command without running it, and closes
 * that usage with one worked example of the command it belongs to.
 *
 * <p>The version option belongs to the root alone, and no command answers for the version instead of
 * it. A copy of adocent reports on itself rather than on one of its commands, so asking a command
 * for the version is a question about the command that the command has no answer to.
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

    static final String COMPLETION = "completion";

    static final String FORMAT_OPTION = "--to";

    private static final String HELP_OPTION = "--help";

    private static final String HELP_SHORTHAND = "-h";

    private static final String VERSION_OPTION = "--version";

    private static final String VERSION_SHORTHAND = "-V";

    private static final String FORMAT_SHORTHAND = "-t";

    private static final String DOCUMENT_LABEL = "<path>";

    private static final String EXAMPLE_HEADING = "Example:";

    CommandSpec specification() {
        CommandSpec root = this.command(
            ROOT, "Utilitarian non-fiction prose toolkit for AsciiDoc.", "adocent lint README.adoc"
        );
        root.versionProvider(new ReportedVersion());
        root.addOption(versionOption());
        root.addSubcommand(
            INIT, this.command(INIT, "Synchronize the project files.", "adocent init")
        );
        root.addSubcommand(
            LINT, this.documentCommand(
                LINT, "Run the effective registry over one document.", "adocent lint README.adoc"
            )
        );
        root.addSubcommand(CONVERT, this.convertCommand());
        root.addSubcommand(
            RULES, this.command(RULES, "Write the complete effective registry.", "adocent rules")
        );
        root.addSubcommand(RULE, this.ruleCommand());
        root.addSubcommand(COMPLETION, this.completionCommand());
        return root;
    }

    /*
     * The usage of a command is laid out against the width of the terminal it is read in rather than
     * against a width written here, so a description wraps where the reader can still read it and a
     * narrow terminal does not fold every line of the option list.
     */
    private CommandSpec command(String name, String description, String example) {
        CommandSpec specification = CommandSpec.create().name(name);
        specification.usageMessage()
            .description(description)
            .autoWidth(true)
            .footer("", EXAMPLE_HEADING, "  " + example);
        specification.addOption(helpOption());
        return specification;
    }

    private CommandSpec documentCommand(String name, String description, String example) {
        CommandSpec specification = this.command(name, description, example);
        specification.addPositional(documentParameter());
        return specification;
    }

    private CommandSpec convertCommand() {
        CommandSpec specification = this.documentCommand(
            CONVERT,
            "Convert one document into every requested output format.",
            "adocent convert README.adoc --to pdf --to html"
        );
        specification.addOption(formatOption());
        return specification;
    }

    private CommandSpec ruleCommand() {
        CommandSpec specification = this.command(
            RULE, "Author a custom rule of this project repository.", "adocent rule create NoShouting"
        );
        specification.addSubcommand(
            API, this.command(
                API, "Write the custom rule API and one complete example.", "adocent rule api"
            )
        );
        CommandSpec create = this.command(
            CREATE,
            "Create a custom rule carrying placeholder behavior.",
            "adocent rule create NoShouting"
        );
        create.addPositional(
            parameter("<RuleName>", "PascalCase name the custom rule takes.")
        );
        specification.addSubcommand(CREATE, create);
        return specification;
    }

    /*
     * The one command the grammar accepts and does not offer. It exists for the installer, which
     * runs it to write the script a shell reads, and a reader who never installs by hand has no
     * occasion to type it. Listing it beside the commands adocent is run for would put the setting
     * up of a shell among the work on a document.
     */
    private CommandSpec completionCommand() {
        CommandSpec specification = this.command(
            COMPLETION,
            "Write the shell completion script of this grammar.",
            "adocent completion > \"$HOME/.local/share/adocent/adocent_completion\""
        );
        specification.usageMessage().hidden(true);
        return specification;
    }

    private static OptionSpec helpOption() {
        return OptionSpec.builder(HELP_SHORTHAND, HELP_OPTION)
            .usageHelp(true)
            .description("Show this help message and exit.")
            .build();
    }

    private static OptionSpec versionOption() {
        return OptionSpec.builder(VERSION_SHORTHAND, VERSION_OPTION)
            .versionHelp(true)
            .description("Show the version and the matching runtime image reference, and exit.")
            .build();
    }

    private static OptionSpec formatOption() {
        return OptionSpec.builder(FORMAT_SHORTHAND, FORMAT_OPTION)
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

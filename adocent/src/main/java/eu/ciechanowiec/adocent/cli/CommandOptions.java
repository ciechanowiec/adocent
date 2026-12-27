package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Model.PositionalParamSpec;
import tools.jackson.databind.JsonNode;

/**
 * The parser declaration of one catalog option or document argument.
 *
 * @param entry the validated declaration
 */
record CommandOptions(JsonNode entry) {

    OptionSpec option() {
        String[] names = this.entry().get("names").valueStream().map(JsonNode::asString).toArray(String[]::new);
        OptionSpec.Builder builder = OptionSpec.builder(names)
            .description(this.entry().get("description").asString());
        OptionSpec.Builder configured = switch (this.entry().get("kind").asString()) {
            case "help" -> builder.usageHelp(true);
            case "version" -> builder.versionHelp(true);
            case "flag" -> builder.type(boolean.class);
            case "formats" -> builder.type(List.class).auxiliaryTypes(String.class)
                .paramLabel(this.entry().get("label").asString())
                .required(this.entry().get("required").asBoolean());
            case "directory" -> builder.type(String.class)
                .paramLabel(this.entry().get("label").asString())
                .required(this.entry().get("required").asBoolean());
            case null, default -> throw new FailedRunException("Unknown command option kind in the bundled catalog");
        };
        return configured.build();
    }

    PositionalParamSpec document() {
        return PositionalParamSpec.builder().index("0")
            .paramLabel(this.entry().get("label").asString())
            .type(String.class).arity(this.entry().get("arity").asString()).required(true)
            .description(this.entry().get("description").asString()).build();
    }
}

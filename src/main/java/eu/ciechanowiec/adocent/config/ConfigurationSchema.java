package eu.ciechanowiec.adocent.config;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON schema that defines what a configuration file may hold.
 *
 * <p>The schema is a controlled file of every project repository, so the copy the JAR carries and the
 * copy in the repository hold the same bytes and either answers the same question. Reading the JAR
 * copy keeps the answer independent of whether the run happens to sit inside a repository.
 */
public final class ConfigurationSchema {

    private static final int DIAGNOSTIC_LENGTH = 160;

    private static final String CARRIES_NONE = "The adocent JAR carries no configuration schema";

    private static final String RESOURCE = "/initialization/.adocent/adocent.schema.json";

    private final String text;

    /**
     * Reads the configuration schema the JAR carries.
     */
    public ConfigurationSchema() {
        this.text = read();
    }

    private static String read() {
        URL carried = Optional
            .ofNullable(ConfigurationSchema.class.getResource(RESOURCE))
            .orElseThrow(() -> new FailedRunException(CARRIES_NONE));
        try (InputStream source = carried.openStream()) {
            return new String(source.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading the configuration schema failed", exception);
        }
    }

    /**
     * Checks a parsed configuration against the schema.
     *
     * @param configuration the parsed configuration file
     * @throws FailedRunException when the configuration does not conform to the schema
     */
    public void validated(JsonNode configuration) {
        Schema schema = SchemaRegistry
            .withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
            .getSchema(this.text);
        List<Error> errors = schema.validate(configuration);
        if (!errors.isEmpty()) {
            throw new FailedRunException(
                "The configuration file does not match the configuration schema at %s: %s".formatted(
                    errors.getFirst().getInstanceLocation(),
                    shortened(errors.getFirst().getMessage())
                )
            );
        }
    }

    /*
     * A schema message can quote a whole enumeration, and the rule identifier enumeration alone holds
     * 145 entries. The run reports one diagnostic, so the message is cut to a length a reader can take
     * in and the instance location says where to look.
     */
    private static String shortened(String message) {
        return message.length() <= DIAGNOSTIC_LENGTH
            ? message
            : "%s...".formatted(message.substring(0, DIAGNOSTIC_LENGTH));
    }

    /**
     * Gives every built-in rule ID the schema declares.
     *
     * @return the built-in rule IDs of the schema
     */
    public Set<String> builtInRuleIds() {
        JsonNode enumerated = JsonMapper.builder().build().readTree(this.text)
            .get("$defs").get("builtInRuleId").get("enum");
        return enumerated.valueStream().map(JsonNode::asString).collect(Collectors.toSet());
    }
}

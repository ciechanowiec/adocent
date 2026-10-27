package eu.ciechanowiec.adocent.host;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The writing guidelines a repository requires, independently of its documents' languages.
 *
 * <p>{@link Initialization} reads only this selection, so an old version declaration does not prevent an
 * upgrade from synchronizing controlled files. The selection and its default come from the same
 * schema that validates the complete configuration before lint.
 */
final class WritingGuidelines {

    private static final String KEY = "guidelines";

    private static final JsonNode DEFINITION = JsonMapper.shared().readTree(
        new CarriedResource("/reference/adocent.schema.json").text()
    ).get("properties").get(KEY);

    private static final Schema SCHEMA = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(DEFINITION.toString());

    private final Set<String> selected;

    WritingGuidelines(JsonNode configuration) {
        if (!configuration.isObject()) {
            throw new FailedRunException("The configuration file has to hold a YAML mapping");
        }
        JsonNode entry = Optional.ofNullable(configuration.get(KEY)).orElseGet(() -> DEFINITION.get("default"));
        if (!SCHEMA.validate(entry).isEmpty()) {
            throw new FailedRunException(
                "The configuration setting guidelines requires a nonempty list of unique values: en or pl"
            );
        }
        this.selected = entry.valueStream().map(JsonNode::asString).collect(Collectors.toUnmodifiableSet());
    }

    static WritingGuidelines defaults() {
        return new WritingGuidelines(JsonMapper.shared().createObjectNode());
    }

    static WritingGuidelines in(ProjectRepository repository) {
        Path file = repository.required(repository.root().resolve(ConfigurationFile.PATH)).value();
        return Files.notExists(file)
            ? defaults()
            : new WritingGuidelines(new ConfigurationFile(repository).parsed());
    }

    boolean includes(String language) {
        return this.selected.contains(language);
    }
}

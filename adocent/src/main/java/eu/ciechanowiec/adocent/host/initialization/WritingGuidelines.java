package eu.ciechanowiec.adocent.host.initialization;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.host.ConfigurationFile;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.SettingDefinition;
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

    private static final SettingDefinition DEFINITION = new SettingDefinition(KEY);

    private static final Schema SCHEMA = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
        .getSchema(DEFINITION.schema().toString());

    private static final String SELECTABLE = DEFINITION.schema().get("items").get("enum").valueStream()
        .map(JsonNode::asString).collect(Collectors.joining(" or "));

    private final Set<String> selected;

    WritingGuidelines(JsonNode configuration) {
        if (!configuration.isObject()) {
            throw new FailedRunException("The configuration file has to hold a YAML mapping");
        }
        JsonNode entry = Optional.ofNullable(configuration.get(KEY)).orElseGet(DEFINITION::defaultValue);
        if (!SCHEMA.validate(entry).isEmpty()) {
            throw new FailedRunException(
                "The configuration setting guidelines requires a nonempty list of unique values: " + SELECTABLE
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

package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * The paths a {@code convert} entry points at.
 *
 * <p>A configured path is a path adocent will read, so it meets project path safety here rather than
 * at conversion time. A path naming a theme, a font directory, or a reference document outside the
 * project repository stops the run.
 *
 * @param convert the {@code convert} entry of a configuration file
 */
record ConvertPaths(JsonNode convert) {

    private static final List<List<String>> CONFIGURED = List.of(
        List.of("pdf", "theme"),
        List.of("pdf", "fontsDirectory"),
        List.of("docx", "referenceDocument")
    );

    void validated(ProjectRepository repository) {
        CONFIGURED.stream()
            .map(this::written)
            .filter(written -> !written.isEmpty())
            .forEach(written -> repository.required(repository.root().resolve(Path.of(written))));
    }

    private String written(Iterable<String> keys) {
        Optional<JsonNode> value = Optional.ofNullable(this.convert());
        for (String key : keys) {
            value = value.map(node -> node.get(key));
        }
        return value.map(JsonNode::asString).orElse("");
    }
}
